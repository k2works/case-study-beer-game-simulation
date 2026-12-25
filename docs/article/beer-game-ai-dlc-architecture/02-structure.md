---
type: Article
title: "第 2 章 構成の比較"
description: "classic の api・application・domain・infrastructure の層と、ai-dlc-v2 の server/{domain,access,session,http} と web/ を、ディレクトリ・行数・実コードの引用で比べる。"
tags: [article, architecture]
status: stable
generated: { by: claude-code, at: 2026-12-24T11:00:00Z }
---

# 第 2 章 構成の比較

本章は、ディレクトリの構成と依存の向きを、実際のソースを読みながら比べます。数値は第 1 章と同じ条件（commit `565b75ac`、`find` と `wc -l`）で数えました。引用はすべて実ファイルからの転記で、省略は `// …` で示します。

## 2.1 ディレクトリの構成

### classic

`apps/beer-game-ai-dlc-classic/src` は、機能ごとのディレクトリと入口 1 つ、画面 1 つに分かれています。

```text
src/
  api/             app.ts                        562 行（1 ファイル）
  application/     game-service.ts               645 行（1 ファイル）
  domain/          simulation-engine.ts, types.ts 161 行（2 ファイル）
  infrastructure/  postgres-game-repository.ts, outbox-dispatcher.ts  624 行（2 ファイル）
  learning/        learning-view.ts              182 行（1 ファイル）
  retention/       5 ファイル                   1,005 行
  security/        credentials.ts                 18 行
  server.ts                                        4 行
  ui/              11 ファイル                  1,860 行（React の画面）
```

### ai-dlc-v2

`apps/beer-game-ai-dlc-v2/src` は、サーバーと画面を `server/` と `web/` に分けます。

```text
src/
  server/
    domain/      engine.ts, kit-preset.ts, types.ts          3 ファイル    339 行
    access/      access-control.ts ほか                       7 ファイル    900 行
    session/     game-session.ts, store.ts, pg-store.ts ほか  9 ファイル  3,755 行
    http/        app.ts, routes.ts                            2 ファイル    702 行
    reporting/   結果と出力                                    4 ファイル    357 行
    retention/   自動終了と削除                                4 ファイル    437 行
    (直下)       clock, config, env, errors, main, migrate     6 ファイル    437 行
  web/           App.tsx ほか、screens/ に 9 ファイル        19 ファイル  3,204 行
```

サーバーのディレクトリ名は、AI-DLC の Domain Design で決めた 5 つの部品（`GameSession`、`SimulationEngine`、`AccessControl`、`Reporting`、`Retention`）に対応しています（`aidlc/spaces/default/intents/261111-beer-game3-setup/inception/domain-design/decisions.md` の ADR-001）。

| 観点 | classic | ai-dlc-v2 |
| :--- | :--- | :--- |
| 最上位の分け方 | 技術の層＋機能（learning / retention / security） | サーバー / 画面。サーバーの中は部品 |
| 最大のファイル | `application/game-service.ts` 645 行 | `session/game-session.ts` 1,036 行 |
| ドメイン（計算と定数）の行数 | 161（2 ファイル） | 339（3 ファイル） |
| 保存の差し替え口 | なし | `Store` と `GameTx`。PostgreSQL 版とメモリ版 |

ここからは、ディレクトリの名前ではなく、中身を読んで違いを確かめます。

## 2.2 集約の持ち物

同じ「1 ゲーム」を、classic と ai-dlc-v2 はどう表現しているかを読みます。

### classic: `Game` と `GameService`

`apps/beer-game-ai-dlc-classic/src/application/game-service.ts`（33〜44 行、94〜102 行）

```typescript
interface Game {
  id: string;
  joinCode: string;
  facilitatorDigest: string;
  retentionDays: number;
  session: SessionSnapshot;
  participants: Map<string, Participant>;
  decisions: Map<Role, { quantity: number; version: number }>;
  idempotency: Map<string, { requestDigest: string; value: unknown }>;
  results: WeekResult[];
  events: DomainEvent[];
}
// …
export class GameService {
  private readonly games = new Map<string, Game>();
  private readonly eventListeners = new Map<string, Set<(event: DomainEvent) => void>>();
  private readonly domainListeners = new Set<(event: DomainEvent) => void>();
  private readonly browserSessions = new Map<string, { actor: Actor; expiresAt: number }>();
  private readonly creationKeys = new Map<
    string,
    { requestDigest: string; value: CreateGameResult }
  >();
```

読みどころ

- `Game` は、ファイルの中の非公開の型です。`domain/` には置かれていません。ゲームの状態は `application/` にあります。
- 参加者、未確定の意思決定、冪等記録、週の結果、イベントが、すべて 1 つのオブジェクトの中のコレクションです。「1 ゲームを丸ごと持つ」作りです。
- `GameService` のフィールドは `Map` ばかりで、保存先がありません。永続化は外側（第 4 章の `PostgresGameRepository`）が、`importGame` と `exportGame` で出し入れします。
- ブラウザのセッション（`browserSessions`）やリスナーも `GameService` の持ち物で、認証・通知の関心がここに同居しています。

### ai-dlc-v2: `GameSession` と `Store`

`apps/beer-game-ai-dlc-v2/src/server/session/game-session.ts`（148〜155 行）、`apps/beer-game-ai-dlc-v2/src/server/session/store.ts`（220〜229 行）

```typescript
/**
 * GameSession: ゲームの集約の操作（C3）。
 * 週次進行と永続状態を所有し、副作用のない計算は SimulationEngine に任せる（ADR-006）。
 * 書き込みはゲームの行を占有して（ゲーム単位の直列処理）、1 回の保存で行う。
 *
 * 判定の順（BR4.8）: 認可 → 再送の照合 → 状態の検査 → 入力の検証。
 */
export class GameSession {
```

```typescript
  /**
   * 版を 1 増やして更新する。expectedVersion が行の版と違えば VersionConflictError。
   * logs は同じ保存の中で履歴へ追記する（BR13.1）。履歴の追記だけを別に呼ぶ関数は持たない。
   * 履歴を残さない更新（参加）は、空の配列を明示する。
   */
  updateGame(
    update: GameUpdate,
    expectedVersion: number,
    logs: readonly NewLogEntry[],
  ): Promise<GameRow>;
```

読みどころ

- `GameSession` は状態（`Map`）を持ちません。状態は `Store` の向こう（`GameTx`）にあり、`GameSession` は「何を、どの順に判定するか」を持ちます。
- クラスの説明に、ADR-006（計算を `SimulationEngine` へ任せる）と、判定の順 BR4.8 が書かれています。設計の決定番号がコードのコメントから辿れます。
- `updateGame` の第 3 引数 `logs` は省略できません。履歴の書き忘れが、型の形で起きにくくなっています（第 3 章で詳しく読みます）。
- classic の `GameService` が持っていたもの（Map のコレクション）は、ai-dlc-v2 では `store.ts` の行の型（`GameRow`、`WeekRecordRow` など）として定義されます。

## 2.3 入口の組み立て

### classic: `buildApp` の中で、保存先を切り替える

`apps/beer-game-ai-dlc-classic/src/api/app.ts`（31〜45 行）、`apps/beer-game-ai-dlc-classic/src/server.ts`（全文 4 行）

```typescript
export async function buildApp(
  providedService?: GameService,
  learning = new LearningViewService(),
  retention: RetentionService | PostgresRetentionService | undefined = createRetentionService(),
) {
  const service = providedService ?? new GameService();
  const gameRepository =
    !providedService && process.env.DATABASE_URL
      ? new PostgresGameRepository(
          new Pool({ connectionString: process.env.DATABASE_URL }),
          process.env.GAME_CREDENTIAL_ENCRYPTION_KEY ?? '',
        )
      : undefined;
  const readGame = <T>(gameId: string, action: (domain: GameService) => T): T | Promise<T> =>
    gameRepository ? gameRepository.read(gameId, action) : action(service);
```

```typescript
import { buildApp } from './api/app.js';

const app = await buildApp();
await app.listen({ host: process.env.HOST ?? '0.0.0.0', port: Number(process.env.PORT ?? 3000) });
```

読みどころ

- 組み立て（どの保存先を使うか）が、入口のファイル `api/app.ts` の関数の中にあります。`DATABASE_URL` があれば `PostgresGameRepository`、なければメモリ上の `GameService` です。
- `readGame` のように「`gameRepository` があれば…、なければ…」の分岐が、`app.ts` 全体に 28 行出てきます（`grep -c "gameRepository" src/api/app.ts`）。保存先が 2 通りあることが、ハンドラの隅々に漏れています。
- 起動の `server.ts` は 4 行で、組み立ての責務は持ちません。

### ai-dlc-v2: 経路の表から登録し、起動を `main.ts` に集める

`apps/beer-game-ai-dlc-v2/src/server/http/routes.ts`（30〜39 行）、`apps/beer-game-ai-dlc-v2/src/server/http/app.ts`（558〜563 行）

```typescript
/**
 * 経路の表（BR19.3、NFR6.8）。入口はこの表から経路を登録する。表に無い経路が登録されると起動が失敗し、
 * 網羅試験（tests/u4）は、この表の全行について、無資格・別のゲーム・別の役割・観察者の拒否を確かめる。
 */
export const routeCatalog: readonly RouteSpec[] = [
  { id: 'health', method: 'GET', url: '/health', action: 'public' },
  { id: 'me', method: 'GET', url: '/api/me', action: 'identify' },
  { id: 'createGame', method: 'POST', url: '/api/games', action: 'public' },
  // …
  { id: 'getState', method: 'GET', url: '/api/games/:gameId/state', action: 'viewState' },
```

```typescript
  for (const spec of routeCatalog) {
    app.route({
      method: spec.method,
      url: spec.url,
      config: { action: spec.action },
      handler: handlers[spec.id],
```

読みどころ

- 経路は、「どの操作（`action`）が必要か」を持つ表です。17 行すべてに `action` が付いており、権限を決めずに経路を足せません。
- 入口は `for (const spec of routeCatalog)` で表を回して登録します。表に無い経路は起動で失敗する、とコメントにあります。
- classic は経路が `sessionId` と `gameId` の 2 系統（`/sessions/:sessionId/…` と `/games/:gameId/…`）ですが、ai-dlc-v2 は `gameId` に統一されています。

## 2.4 依存の向き

### classic: 入口がすべてを import し、infrastructure が application を import する

`apps/beer-game-ai-dlc-classic/src/api/app.ts`（11〜16 行）、`apps/beer-game-ai-dlc-classic/src/infrastructure/postgres-game-repository.ts`（3〜10 行）、`apps/beer-game-ai-dlc-classic/eslint.config.js`（全文）

```typescript
import { GameService, Problem, type Actor } from '../application/game-service.js';
import { ROLES } from '../domain/types.js';
import { LearningViewService, type LearningActor } from '../learning/learning-view.js';
import { RetentionError, RetentionService } from '../retention/retention-service.js';
import { PostgresRetentionService } from '../retention/postgres-retention.js';
import { PostgresGameRepository } from '../infrastructure/postgres-game-repository.js';
```

```typescript
import {
  GameService,
  Problem,
  type Actor,
  type CreateGameResult,
  type DomainEvent,
  type PersistedGame,
} from '../application/game-service.js';
```

```javascript
import js from '@eslint/js';
import tseslint from 'typescript-eslint';

export default tseslint.config(
  { ignores: ['dist', 'coverage', 'node_modules'] },
  js.configs.recommended,
  ...tseslint.configs.recommended,
  { rules: { '@typescript-eslint/no-explicit-any': 'off' } },
);
```

読みどころ

- 入口の `app.ts` が、application、domain、learning、retention、infrastructure のすべてを直接 import しています。
- `infrastructure` が `application/game-service.js` の `GameService` を import しています。永続化がアプリケーション層の具体的なクラスに依存しており、依存は内側向きの一方向ではありません。これは「`GameService` を組み立ててから保存する」方式（第 4 章）の帰結です。
- lint の設定は推奨設定に `no-explicit-any` を切る 1 行を足しただけで、依存の向きを検査する規則はありません。

### ai-dlc-v2: 入口から `GameSession` への経路を lint で 1 本に絞る

`apps/beer-game-ai-dlc-v2/eslint.config.js`（19〜40 行）、`apps/beer-game-ai-dlc-v2/src/server/access/session-gateway.ts`（42〜50 行）

```javascript
  {
    // BR19.2: 入口（HTTP）は GameSession を直接 import できない。外へ出る経路は access/session-gateway だけ
    // NFR6.5: Reporting と Retention も直接 import できない（Reporting は権限の判定のあとに gateway が呼び、
    // Retention は起動を組み立てる main.ts だけが組み合わせる）
    files: ['src/server/http/**/*.ts'],
    rules: {
      'no-restricted-imports': [
        'error',
        {
          patterns: [
            {
              group: ['**/game-session', '**/game-session.js'],
              message:
                '入口から GameSession を直接 import しないでください。access/session-gateway を経由します（BR19.2）',
            },
            {
              group: ['**/reporting/**', '**/retention/**'],
              message:
                '入口から Reporting や Retention を直接 import しないでください。Reporting は access/session-gateway を経由し、Retention は main.ts だけが組み合わせます（NFR6.5）',
            },
          ],
        },
        // …
```

```typescript
  assignRole(principal: Principal | null, gameId: string, participantId: string, role: unknown) {
    this.access.authorize(principal, 'assignRole', { gameId });
    return this.session.assignRole(principal, gameId, participantId, role);
  }

  startGame(principal: Principal | null, gameId: string) {
    this.access.authorize(principal, 'startGame', { gameId });
    return this.session.startGame(principal, gameId);
  }
```

読みどころ

- 制限の対象は `src/server/http/**` だけです。入口は `GameSession`、`Reporting`、`Retention` を import できず、違反は lint のエラーになります。
- 入口から `GameSession` へ届く道は `SessionGateway` だけで、どの操作も `this.access.authorize(…)`（権限の判定）のあとに `this.session.…` を呼びます。
- 権限の判定が「各ハンドラの書き忘れ」ではなく「通らないと先へ進めない構造」になっています。
- beer-game-ts も `no-restricted-imports` を使いますが、制限の対象は層の間（`domain/` が他を import しない、など）です。ai-dlc-v2 は部品間の経路を制限しています。

### 依存の図

引用した import と lint の規則から、依存の向きを図にしました。矢印は「import する」です。

```mermaid
graph LR
  subgraph classic
    api["api/app.ts"] --> application["application/game-service.ts"]
    api --> domainC["domain/simulation-engine.ts"]
    api --> learning["learning/learning-view.ts"]
    api --> retentionC["retention/"]
    api --> infra["infrastructure/postgres-game-repository.ts"]
    infra --> application
    application --> domainC
  end
```

```mermaid
graph LR
  subgraph ai-dlc-v2
    http["http/app.ts"] --> access["access/session-gateway.ts"]
    access --> acl["access/access-control.ts"]
    access --> session["session/game-session.ts"]
    access --> reporting["reporting/"]
    session --> engine["domain/engine.ts"]
    session --> store["session/store.ts (Store, GameTx)"]
    pg["session/pg-store.ts"] -.実装.-> store
    main["main.ts"] --> http
    main --> retentionV["retention/"]
    main --> access
    main --> pg
  end
```

図の読み方

- classic は、`api/app.ts` から全部へ矢印が出ており、`infrastructure` から `application` への矢印（点線ではなく実線）が内側向きの一方向を崩しています。
- ai-dlc-v2 は、`http` から出る矢印が `access/session-gateway.ts` だけです。`GameSession`、`reporting`、`retention` への直接の矢印は、lint が禁止しています。
- `pg-store.ts` は `Store` の実装で、点線で表します。`GameSession` は `Store` のインターフェースにだけ依存します。

## 2.5 画面の更新の仕方

### classic: SSE で通知し、切れたら 1 秒ごとのポーリングへ落とす

`apps/beer-game-ai-dlc-classic/src/ui/LiveStateAdapter.ts`（25〜54 行）

```typescript
  async start() {
    this.stopped = false;
    await this.refresh();
    if (this.stopped) return;
    try {
      this.source = this.createSource(this.url);
    } catch {
      this.timer = setInterval(() => {
        if (!this.stopped) void this.refresh();
      }, 1000);
      this.onConnectionChange('polling');
      return;
    }
    this.source.addEventListener('state-version', () => {
      if (!this.stopped) void this.refresh();
    });
    this.source.onerror = () => {
      if (!this.timer && !this.stopped) {
        this.timer = setInterval(() => {
          void this.refresh();
        }, 1000);
        this.onConnectionChange('polling');
      }
    };
    this.source.onopen = () => {
      this.stopPolling();
      this.onConnectionChange('connected');
      void this.refresh();
    };
  }
```

読みどころ

- `state-version` イベントを受けたら状態を取り直します。通知は「版が進んだ」ことだけで、状態の本体は運びません（ADR-004）。
- 接続が失敗・切断（`onerror`）したときは、1000 ミリ秒ごとのポーリングに切り替え、再接続（`onopen`）で止めます。SSE とポーリングの二重の作りです。
- 接続の状態（`connected` / `polling`）を画面に伝える口（`onConnectionChange`）があります。

### ai-dlc-v2: ポーリングだけにする

`apps/beer-game-ai-dlc-v2/src/web/screens/GameScreen.tsx`（43〜57 行、72〜80 行）

```typescript
  const refresh = useCallback(async () => {
    if (inFlight.current) {
      return;
    }
    inFlight.current = true;
    try {
      const next = await api.getState(credential);
      if (!alive.current) {
        return;
      }
      setLost(false);
      if (version.current !== next.version) {
        version.current = next.version;
        setState(next);
      }
```

```typescript
  useEffect(() => {
    alive.current = true;
    void refresh();
    const timer = setInterval(() => void refresh(), pollMs);
    return () => {
      alive.current = false;
      clearInterval(timer);
    };
  }, [refresh, pollMs]);
```

読みどころ

- 通知の層がなく、`pollMs`（既定 1000、`App.tsx`）ごとに状態を取り直します。
- `inFlight` で重複した取得を避け、`version` が変わったときだけ `setState` するため、版が同じなら再描画しません。classic の `LiveStateAdapter.refresh` が版と指紋（`fingerprint`）の両方を見るのに対し、こちらは版だけです。
- 取得に失敗して `forbidden` ならコードを入れ直す画面へ、それ以外は `lost`（接続が切れた表示）にします（`catch` の分岐、58〜66 行）。

## 2.6 この章のまとめ

- classic は、層の名前は一般的だが、ゲームの状態も規則も `application/game-service.ts` にあり、`domain/` は薄い。組み立ては入口に混ざり、依存の向きを守る仕組みはない。
- ai-dlc-v2 は、Domain Design の 5 部品をディレクトリに写し、入口から `GameSession` への経路を lint と構造の試験で 1 本に絞った。ただし `GameSession` は 1,036 行あり、classic の `game-service.ts`（645 行）より大きい。規則の集中は、ファイルを分けて薄めただけで、消えてはいません。
- 保存の差し替え口（`Store` と `GameTx`）が ai-dlc-v2 にだけあります。次章は、この差し替え口が、集約の作りをどう変えたかを読みます。
