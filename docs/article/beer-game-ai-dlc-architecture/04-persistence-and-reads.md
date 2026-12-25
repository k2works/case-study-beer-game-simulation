---
type: Article
title: "第 4 章 永続化と読み取り"
description: "classic の全体の読み書きと outbox・投影・SSE、ai-dlc-v2 の行単位の保存と役割別の投影・ポーリングを、ER 図、シーケンス図、実コードの引用で比べる。"
tags: [article, architecture]
status: stable
generated: { by: claude-code, at: 2026-12-24T11:00:00Z }
---

# 第 4 章 永続化と読み取り

本章は、書き込み（保存）と読み取り（観察、振り返り、出力）の作りを比べます。第 3 章でたどった「発注の保存と週の確定」が、データベースにどう書かれ、画面にどう返るかを追います。

## 4.1 テーブルの構成

マイグレーションの `create table` から、主要なテーブルと外部キーを図にしました。classic は `apps/beer-game-ai-dlc-classic/migrations/001_u1_walking_skeleton.sql` と `002` 以降の抜粋、ai-dlc-v2 は `apps/beer-game-ai-dlc-v2/migrations/1762900000000_u1-schema.sql` を元にしています。列は主なものだけです。

### classic（コアの 7 表）

```mermaid
erDiagram
  games ||--|| sessions : "game_id"
  games ||--o{ participants : "game_id"
  sessions ||--o{ decisions : "session_id"
  sessions ||--o{ week_results : "session_id"
  participants ||--o{ decisions : "participant_id"
  games {
    uuid game_id PK
    text join_code
    text facilitator_digest
    jsonb demand
  }
  sessions {
    uuid session_id PK
    text status
    int week
    int version
    jsonb state
    bigint aggregate_version
  }
  participants {
    uuid participant_id PK
    text display_name
    text credential_digest
    text role
  }
  decisions {
    int week
    text role
    int quantity
    int version
    bool committed
  }
  week_results {
    int week
    jsonb result
    bigint aggregate_version
  }
  outbox_events {
    uuid event_id PK
    uuid aggregate_id
    bigint aggregate_version
    jsonb payload
    timestamptz published_at
  }
  idempotency_records {
    text actor_id
    text resource_id
    text key_digest
    jsonb response
  }
```

図の読み方

- `sessions.state`（jsonb）にセッション全体の断面を持ち、`week_results.result` も jsonb です。計算結果の列は型になっていません。
- `outbox_events` と `idempotency_records` は、どの表にも外部キーで繋がっていません（`aggregate_id`、`resource_id` は値として持つだけ）。第 4.5 節の「削除漏れ」の原因です。
- 参加者の資格は `credential_digest`（ダイジェスト）だけを持ち、平文は保存しません（ADR-005）。

### ai-dlc-v2（コアの 10 表）

```mermaid
erDiagram
  games ||--|| game_settings : "game_id"
  game_settings ||--|| demand_series : "settings_id"
  games ||--o{ participants : "game_id"
  participants ||--o| role_assignments : "participant_id"
  games ||--o{ week_records : "game_id"
  games ||--o{ pipeline_slots : "game_id"
  games ||--o{ access_codes : "game_id"
  participants ||--o{ return_tokens : "participant_id"
  games ||--o{ idempotency_records : "game_id"
  games ||--o{ operation_log_entries : "game_id"
  games {
    uuid game_id PK
    text status
    int current_week
    int version
  }
  week_records {
    int week
    text role
    int decision
    int receipt
    int shipped
    int inventory
    int backlog
    int weekly_cost
    bool is_confirmed
  }
  pipeline_slots {
    text kind
    text role
    int remaining_weeks
    int quantity
  }
  access_codes {
    text kind
    text code_hash
    text code_sealed
  }
  idempotency_records {
    text operation
    text requester_id
    text request_digest
    jsonb response_body
  }
```

図の読み方

- すべての子の表が `games` を（直接または `participants`、`game_settings` 経由で）参照し、外部キーに `on delete cascade` が付きます（`migrations/1762900000000_u1-schema.sql` の 21 行など）。
- 週の結果は `week_records` の「役割 × 週」の行で、`inventory`、`backlog`、`weekly_cost` などが個別の整数列です。jsonb に丸めず、制約（`check`）で値の範囲と「確定済みなら全列が埋まる」ことを守ります。
- 遅延の枠が `pipeline_slots`（種類・役割・残り週・数量）として行になっています。第 3 章の `Pipe`（2 要素のタプル）が、行に展開されたものです。
- 24 表の classic に対し、ai-dlc-v2 は 12 表です（第 1 章）。保持の Saga の表と投影の表がありません。

## 4.2 書き込み

### classic: 全部読んで、実行して、差分を書く

`apps/beer-game-ai-dlc-classic/src/infrastructure/postgres-game-repository.ts`（125〜143 行）

```typescript
  async write<T>(gameId: string, action: (service: GameService) => T): Promise<T> {
    const client = await this.pool.connect();
    try {
      await client.query('BEGIN');
      await client.query('SELECT game_id FROM games WHERE game_id=$1 FOR UPDATE', [gameId]);
      const domain = new GameService();
      const before = await this.loadGame(client, gameId);
      domain.importGame(before);
      const result = action(domain);
      await this.saveGame(client, domain.exportGame(gameId), false, before);
      await client.query('COMMIT');
      return result;
    } catch (error) {
      await client.query('ROLLBACK');
      throw error;
    } finally {
      client.release();
    }
  }
```

読みどころ

- 毎回 `new GameService()` を作り、`loadGame` で読んだゲーム全体を `importGame` で入れます。`action` は同期の関数（`=> T`）で、ここで第 3 章の `commitWeek` などが動きます。
- 保存は `exportGame` したゲーム全体と読み込み時の `before` の差分です。
- ロックは `games` の行の `FOR UPDATE` だけで、待ちの上限（`lock_timeout`）はありません。

`apps/beer-game-ai-dlc-classic/src/infrastructure/postgres-game-repository.ts`（543〜571 行）

```typescript
    const previousWeeks = new Set(before?.results.map((result) => result.week) ?? []);
    for (const result of game.results) {
      if (previousWeeks.has(result.week)) continue;
      await client.query(
        'INSERT INTO week_results(session_id,week,result,aggregate_version) VALUES ($1,$2,$3,$4) ON CONFLICT DO NOTHING',
        [game.session.sessionId, result.week, JSON.stringify(result), game.session.version],
      );
    }
    const previousVersion = before?.events.at(-1)?.aggregateVersion ?? 0;
    for (const event of game.events) {
      if (event.aggregateVersion <= previousVersion) continue;
      const inserted = await client.query(
        'INSERT INTO outbox_events(event_id,aggregate_id,aggregate_version,event_type,payload,correlation_id,occurred_at) VALUES ($1,$2,$3,$4,$5,$6,$7) ON CONFLICT DO NOTHING RETURNING event_id',
        [
          event.eventId,
          game.id,
          event.aggregateVersion,
          event.eventType,
          JSON.stringify(event),
          event.correlationId,
          event.occurredAt,
        ],
      );
      if (inserted.rowCount)
        await client.query("SELECT pg_notify('beer_game_events',$1)", [
          JSON.stringify({ gameId: game.id, version: event.aggregateVersion }),
        ]);
    }
  }
}
```

読みどころ

- 「新しく増えたものだけ」を書く作りです。週の結果は `previousWeeks` に無い週だけ、イベントは `previousVersion` より新しいものだけを `INSERT` します。
- イベントを `outbox_events` に入れた同じトランザクションの中で `pg_notify` を呼びます。接続中の他のタスクへ「版が進んだ」ことを知らせるためです（4.4）。
- 結果は `JSON.stringify(result)` で jsonb に入れます。役割別の列には分けません。

### ai-dlc-v2: 行を占有して、操作ごとに書く

`apps/beer-game-ai-dlc-v2/src/server/session/pg-store.ts`（416〜437 行）、`apps/beer-game-ai-dlc-v2/src/server/session/game-session.ts`（211〜223 行）

```typescript
  async transact<T>(gameId: string, fn: (tx: GameTx) => Promise<T>): Promise<T> {
    if (!UUID.test(gameId)) {
      throw notFoundError('ゲームが見つかりません');
    }
    const client = await this.connect();
    try {
      await client.query('BEGIN');
      await client.query("select set_config('lock_timeout', $1, true)", [
        `${this.lockTimeoutMs}ms`,
      ]);
      const locked = await client.query(
        `select ${GAME_COLUMNS} from games where game_id = $1 for update`,
        [gameId],
      );
      const row = locked.rows[0];
      if (!row) {
        throw notFoundError('ゲームが見つかりません');
      }
      const tx = new PgTx(client, gameId, mapGame(row));
      const result = await fn(tx);
      await client.query('COMMIT');
      return result;
```

```typescript
  private async write<T>(gameId: string, fn: (tx: GameTx) => Promise<T>): Promise<T> {
    try {
      return await this.store.transact(gameId, async (tx) => {
        const result = await fn(tx);
        if (tx.mutated) {
          await tx.touchOperation(this.clock.now());
        }
        return result;
      });
    } catch (error) {
      throw this.translate(error);
    }
  }
```

読みどころ

- 占有の単位は同じ（`games` の行の `for update`）ですが、`lock_timeout` を設定します。待ちきれなければ `UnavailableError`（`isPgError(error, LOCK_NOT_AVAILABLE)`）になり、利用者に「もう一度」を返せます。
- `fn` は非同期で、渡される `tx`（`GameTx`）の操作ごとに必要な表を読み書きします。ゲーム全体の読み込みはありません。
- `GameSession.write` は、状態を変える書き込みがあったとき（`tx.mutated`）だけ、同じ保存の中で最後の操作の時刻を更新します。再送や拒否では更新されません（放置されたゲームの判定に使うため）。

### シーケンス図で並べる

#### 週の確定（classic）

```mermaid
sequenceDiagram
  participant C as Client
  participant A as api/app.ts
  participant R as PostgresGameRepository
  participant G as GameService
  participant E as simulateWeek
  participant D as PostgreSQL
  C->>A: POST sessions/:sessionId/weeks/:week/commit
  A->>R: writeGame(gameId, action)
  R->>D: BEGIN, SELECT games FOR UPDATE
  R->>D: loadGame (7 tables)
  R->>G: importGame(before)
  R->>G: action(commitWeek)
  G->>G: authorizeFacilitator, idempotent
  G->>E: simulateWeek(session, decisions, DEFAULT_SETTINGS)
  E-->>G: snapshot, result
  G->>G: emit WeekCommitted
  R->>G: exportGame
  R->>D: saveGame (diff)
  R->>D: COMMIT
  R-->>A: result
  A-->>C: 200
```

#### 週の確定（ai-dlc-v2）

```mermaid
sequenceDiagram
  participant C as Client
  participant H as http/app.ts
  participant W as SessionGateway
  participant X as AccessControl
  participant S as GameSession
  participant P as PgStore
  participant E as computeWeek
  participant D as PostgreSQL
  C->>H: POST games/:gameId/weeks/:week/confirm
  H->>W: confirmWeek(principal, gameId, week, key)
  W->>X: authorize(principal, confirmWeek)
  W->>S: confirmWeek
  S->>P: transact(gameId, fn)
  P->>D: BEGIN, set lock_timeout, SELECT games FOR UPDATE
  P->>S: fn(tx)
  S->>D: findIdempotency, weekRecords, slots
  S->>E: computeWeek(settings, state, customerDemand, decisions)
  E-->>S: output
  S->>D: confirmRecords, replaceSlots, updateGame with logs
  S->>D: saveIdempotency, touchOperation
  P->>D: COMMIT
  S-->>H: WeekResult
  H-->>C: 200
```

図の読み方

- classic は、保存の前後（`loadGame` と `saveGame`）が `GameService` の外側にあり、`GameService` の中は 1 つの同期呼び出し（`action`）です。ai-dlc-v2 は、`GameSession` の `fn` の中から `GameTx` を通してデータベースへ何度も読み書きします。
- ai-dlc-v2 は、権限の判定（`AccessControl.authorize`）が `SessionGateway` で、トランザクションの外にあります。トランザクションの中での再検査は、入れ替えがあり得る操作（`submitDecision`）だけです（第 3 章）。
- ai-dlc-v2 の「履歴」「冪等記録」「最後の操作の時刻」は、`GameSession` の中で `tx` に書きます。classic のイベントは、`GameService` が積んで、外側の `saveGame` が `outbox_events` へ書きます。

## 4.3 履歴とイベント

### classic: outbox を、イベントの記録と SSE の再送に使う

`apps/beer-game-ai-dlc-classic/src/application/game-service.ts`（622〜640 行）

```typescript
  private emit(game: Game, eventType: string, data: Record<string, unknown>) {
    const event: DomainEvent = {
      eventId: randomUUID(),
      eventType,
      gameId: game.id,
      sessionId: game.session.sessionId,
      aggregateVersion: game.events.length + 1,
      schemaVersion: 1,
      correlationId: randomUUID(),
      occurredAt: new Date().toISOString(),
      data: {
        ...data,
        completionStatus: Object.fromEntries(ROLES.map((role) => [role, game.decisions.has(role)])),
      },
    };
    game.events.push(event);
    for (const listener of this.eventListeners.get(game.id) ?? []) listener({ ...event });
    for (const listener of this.domainListeners) listener({ ...event });
  }
```

読みどころ

- イベントの `aggregateVersion` は、ゲームのイベント数 + 1 です。ゲームごとに 1 から連番になり、投影の側が欠番（`GAP`）を検出できます。
- `eventId`、`correlationId`、`occurredAt` を、`randomUUID()` と `new Date()` で直接得ます。時計と乱数の差し込み口はありません。
- メモリのみの動作では、リスナー（`eventListeners`、`domainListeners`）へ直接配ります。データベースのときは、保存のあと `outbox_events` と `pg_notify` を経由します。

`apps/beer-game-ai-dlc-classic/src/infrastructure/outbox-dispatcher.ts`（11〜31 行）

```typescript
  async dispatchBatch(limit = 100): Promise<number> {
    const client = await this.pool.connect();
    let published = 0;
    let committed = false;
    try {
      await client.query('BEGIN');
      const rows = await client.query(
        'SELECT * FROM outbox_events WHERE published_at IS NULL AND (next_attempt_at IS NULL OR next_attempt_at <= now()) ORDER BY occurred_at, aggregate_version LIMIT $1 FOR UPDATE SKIP LOCKED',
        [limit],
      );
      for (const row of rows.rows) {
        try {
          await this.transport.publish(row);
          await client.query(
            'UPDATE outbox_events SET published_at = now(), attempts = attempts + 1 WHERE event_id = $1',
            [row.event_id],
          );
          await client.query("SELECT pg_notify('beer_game_events', $1)", [
            JSON.stringify({ aggregateId: row.aggregate_id, version: row.aggregate_version }),
          ]);
          published += 1;
```

読みどころ

- 未配信（`published_at IS NULL`）の行を `FOR UPDATE SKIP LOCKED` で取り、外部へ `publish` する、典型的な outbox の配信側です。失敗時は `next_attempt_at` を指数的に後ろへずらします（引用の後ろの `catch`）。
- ただし、`OutboxDispatcher` を import しているのは試験（`tests/u5/multi-process.integration.test.ts`、`postgres-game-repository.integration.test.ts`）だけで、`src/` からは使われていません。ADR-003 も「アウトボックスの外部配信は実装だけで稼働していない」と記しています。
- 実際に動いているのは、`outbox_events` をイベントの記録として読む経路（4.4 の投影と SSE）です。

### ai-dlc-v2: 履歴を操作と同じ保存に入れる

`apps/beer-game-ai-dlc-v2/src/server/session/history.ts`（9〜18 行）

```typescript
export const LOG_KINDS = [
  'setting',
  'roleChange',
  'proxyInput',
  'weekConfirm',
  'pause',
  'resume',
  'end',
] as const;
export type LogKind = (typeof LOG_KINDS)[number];
```

読みどころ

- 履歴の種類は 7 つに閉じています。`GameSession` の `logEntry<K extends LogKind>` が、種類ごとの詳細の型（`LogDetail<K>`）で検証します。
- 履歴は `updateGame` の第 3 引数として、操作と同じ保存で `operation_log_entries` に書かれます（第 3 章 3.4）。失敗した操作の履歴だけが残ることはありません。
- `outbox_events` も `pg_notify` もありません（`grep -rn "pg_notify\|LISTEN" apps/beer-game-ai-dlc-v2/src` は何も返しません）。履歴は監査と、進行役の履歴画面（`GET /api/games/:gameId/history`）のためで、画面を更新する通知ではありません。

## 4.4 読み取り

### classic: イベントから投影を作る

`apps/beer-game-ai-dlc-classic/src/api/app.ts`（455〜464 行）、`apps/beer-game-ai-dlc-classic/src/learning/learning-view.ts`（85〜107 行）

```typescript
  const learningFor = async (gameId: string) => {
    if (!gameRepository) return learning;
    const projection = new LearningViewService();
    for (const event of await gameRepository.eventsSince(gameId)) projection.consume(event);
    return projection;
  };
  app.get('/api/v1/games/:gameId/observation', async (request) => {
    const gameId = (request.params as { gameId: string }).gameId;
    return (await learningFor(gameId)).getObservation(await learningActor(request, gameId));
  });
```

```typescript
    const totals = numericTotals(event.data.teamTotals);
    const contributorCount = Number(event.data.contributorCount ?? 0);
    const mayDisclose = contributorCount >= 2 && totals.success;
    const row = totals.success
      ? { week: Number(event.data.week ?? event.aggregateVersion), ...totals.data }
      : undefined;
    const projection: Projection = {
      sessionId: event.sessionId,
      sourceVersion: event.aggregateVersion,
      status: event.eventType === 'SessionEnded' ? 'ENDED' : (current?.status ?? 'ACTIVE'),
      stale: false,
      currentWeek: Number(event.data.week ?? current?.currentWeek ?? 1),
      completionStatus: z
        .record(z.string(), z.boolean())
        .catch({})
        .parse(event.data.completionStatus),
      safeTeamTotals: mayDisclose ? totals.data : undefined,
      suppressionReasons: mayDisclose ? [] : ['INSUFFICIENT_CONTRIBUTORS'],
      rows: [...(current?.rows ?? []), ...(row ? [row] : [])],
    };
    this.projections.set(event.gameId, projection);
    this.processed.add(event.eventId);
    return { status: 'APPLIED', sourceVersion: projection.sourceVersion };
```

読みどころ

- リクエストごとに `new LearningViewService()` を作り、ゲームの全イベントを `consume` して投影を組み立てます。投影はキャッシュも保存もされません（`observation_projections` などの表は定義だけで、読み書きされていません）。
- 週の行は `event.data.teamTotals`（チーム合計）から作ります。役割ごとの値は、イベントに入っていないため、投影にも入りません。
- 寄与者が 2 未満なら `INSUFFICIENT_CONTRIBUTORS` として合計を出しません（`mayDisclose`）。非公開の規則が、この投影の 1 か所に集まっています。

`apps/beer-game-ai-dlc-classic/src/learning/learning-view.ts`（146〜152 行）

```typescript
    const csv = [
      'week,inventory,backlog,orders,demand,shipments,costMinor',
      ...review.weeklySeries.map(
        (r) =>
          `${r.week},${r.inventory},${r.backlog},${r.orders},${r.demand},${r.shipments},${r.costMinor}`,
      ),
    ].join('\n');
```

読みどころ

- 出力の CSV は、週ごとの 7 列で、`role` の列がありません。役割別の推移（ブルウィップ効果の説明に必要）は、出力から取り出せません。beer-game-ts の ADR-005 が指摘した不足を、コードで確認できます。

### ai-dlc-v2: 保存済みの行から、呼び出した人ごとの投影を作る

`apps/beer-game-ai-dlc-v2/src/server/session/game-session.ts`（932〜959 行）

```typescript
  async getState(
    principal: Principal | null,
    gameId: string,
  ): Promise<GameStateView | ObserverView> {
    const viewer = this.access.requireViewer(principal, gameId);
    let snapshot: Snapshot | null;
    try {
      snapshot = await this.store.readSnapshot(gameId);
    } catch (error) {
      throw this.translate(error);
    }
    if (!snapshot) {
      throw forbiddenError(
        'このゲームの状況を見る権限がありません',
        '参加したときのコードで入り直してください',
      );
    }
    if (
      viewer.kind === 'participant' &&
      !snapshot.participants.some((p) => p.participantId === viewer.participantId)
    ) {
      throw forbiddenError(
        'このゲームの状況を見る権限がありません',
        '参加したときのコードで入り直してください',
      );
    }
    return this.access.project(snapshot, viewer);
  }
```

`apps/beer-game-ai-dlc-v2/src/server/session/projection.ts`（88〜109 行、235〜253 行）

```typescript
 * 観察者に返す投影（BR15.3、entities.md の ObserverView）。チーム全体の集計値と現在週だけを持つ。
 * 役割別の項目、意思決定値、参加者の表示名、コード、token を持たない。型に項目が無いため、含められない。
 * 費用・在庫・受注残の合計は、最新の確定済みの週の週末の値（確定済みの週がなければ初期状態）。
 */
export interface ObserverView {
  viewerKind: 'observer';
  gameId: string;
  name: string;
  status: GameStatus;
  currentWeek: number;
  weekCount: number;
  /** 契約 C1 の GameStateView の必須項目（セットアップの種類）。役割別の値ではない */
  setupKind: SetupKind;
  /** 保存のたびに 1 増える。画面は版が変わったときだけ描画し直す */
  version: number;
  /** 入力済みの役割の数だけ。どの役割かは返さない */
  inputsDone: number;
  teamWeeklyCost: number;
  teamCumulativeCost: number;
  teamInventory: number;
  teamBacklog: number;
}
```

```typescript
/** 呼び出した人の投影だけを作る（ADR-002）。GameSession の内部の状態をそのまま返す経路は作らない。 */
export function projectState(snapshot: Snapshot, principal: ObserverPrincipal): ObserverView;
export function projectState(
  snapshot: Snapshot,
  principal: ParticipantPrincipal | FacilitatorPrincipal,
): GameStateView;
export function projectState(
  snapshot: Snapshot,
  principal: Principal,
): GameStateView | ObserverView;
export function projectState(
  snapshot: Snapshot,
  principal: Principal,
): GameStateView | ObserverView {
  if (principal.kind === 'observer') {
    return projectObserver(snapshot);
  }
  return projectParticipantOrFacilitator(snapshot, principal);
}
```

読みどころ

- `getState` は、権限の確認（`requireViewer`）、行を占有しない読み取り（`readSnapshot`、`REPEATABLE READ READ ONLY`）、参加者が実在するかの確認、投影、の順です。
- 投影の型は、見せない項目を「持たない」ことで漏れを防ぎます。`ObserverView` には役割別の項目も表示名もなく、型に無い項目は、含めようとするとコンパイルが通りません。classic の `roleSafeState` が「自分の役割の値だけを組み立てる」関数の中身で守る方式なのに対し、規則が型の形になっています。
- オーバーロードで、`ObserverPrincipal` なら `ObserverView`、参加者・進行役なら `GameStateView` を返します。呼び出す側の型が、誰向けの応答かを示します。
- 失敗の応答は、資格が無い、別のゲーム、参加者が存在しない、の 3 つとも同じ文言の `forbiddenError` です。存在を明かさない規則（第 3 章 3.3）です。

`apps/beer-game-ai-dlc-v2/src/server/session/pg-store.ts`（557〜572 行）

```typescript
async function readSnapshotWith(client: pg.ClientBase, gameId: string): Promise<Snapshot | null> {
  const game = await client.query<Row>(`select ${GAME_COLUMNS} from games where game_id = $1`, [
    gameId,
  ]);
  const gameRow = game.rows[0];
  if (!gameRow) {
    return null;
  }
  return {
    game: mapGame(gameRow),
    settings: await readSettings(client, gameId),
    participants: await readParticipants(client, gameId),
    assignments: await readAssignments(client, gameId),
    weekRecords: await readWeekRecords(client, gameId),
    slots: await readSlots(client, gameId),
```

読みどころ

- 投影の元は、保存済みの 6 種類の行（ゲーム、設定、参加者、割当て、週記録、枠）です。イベントの再生は要りません。
- 投影は、リクエストごとに作って返すだけで、保存しません。この点は classic の投影と同じですが、元がイベントの全件ではなく、現在の行です。

```mermaid
flowchart LR
  subgraph classic
    E1[outbox_events 全件] --> L[LearningViewService.consume]
    L --> V1[チーム合計の週ごとの行]
  end
  subgraph aidlcv2[ai-dlc-v2]
    R1[games と設定と参加者] --> S[Snapshot]
    R2[week_records と pipeline_slots] --> S
    S --> P[projectState]
    P --> V2A[GameStateView]
    P --> V2B[ObserverView]
  end
```

図の読み方

- classic は、1 本の元（イベント）から、1 種類の投影（チーム合計）を作ります。
- ai-dlc-v2 は、複数の表の行を `Snapshot` にまとめ、呼び出した人の種類ごとに別の型の投影を作ります。
- どちらも、リクエストのたびに作り直します。違いは、元の大きさ（イベント全件か、現在の行か）と、出せる情報（合計だけか、役割別も出せるか）です。

## 4.5 画面への通知

### classic: `pg_notify` と SSE

`apps/beer-game-ai-dlc-classic/src/api/app.ts`（418〜448 行）

```typescript
  app.get('/api/v1/games/:gameId/events', async (request, reply) => {
    const { gameId } = z.object({ gameId: z.string() }).parse(request.params);
    const viewer = await scopedActor(request, gameId);
    const cursor = request.headers['last-event-id'];
    const cursorId = typeof cursor === 'string' ? cursor : undefined;
    const replay = gameRepository
      ? await gameRepository.eventsSince(gameId, cursorId)
      : service.eventsSince(viewer, cursorId);
    const writeEvent = (event: {
      eventId: string;
      aggregateVersion: number;
      correlationId: string;
    }) => {
      reply.raw.write(
        `id: ${event.eventId}\nevent: state-version\ndata: ${JSON.stringify({ gameId, version: event.aggregateVersion, correlationId: event.correlationId })}\n\n`,
      );
    };
    reply.hijack();
    reply.raw.writeHead(200, {
      'content-type': 'text/event-stream',
      'cache-control': 'no-cache',
      connection: 'keep-alive',
    });
    const unsubscribe = gameRepository
      ? gameRepository.subscribeEvents(
          gameId,
          replay.at(-1)?.aggregateVersion ?? (await gameRepository.eventVersion(gameId, cursorId)),
          writeEvent,
        )
      : service.subscribeEvents(viewer, writeEvent);
    for (const event of replay) writeEvent(event);
```

読みどころ

- `Last-Event-ID` ヘッダを使い、切断中に起きたイベントを `eventsSince` で再送します。通知の欠落に強い作りです。
- 流すのは `state-version` イベントの `{ gameId, version, correlationId }` だけです。状態の本体は載せず、画面が `GET .../state` で取り直します（ADR-004）。第 2 章で読んだ `LiveStateAdapter` が、これを受けます。
- 認可は `scopedActor`（自分のゲームか）だけで、観察者などの種類による出し分けはありません。通知は版の番号だけなので、情報は漏れません。

### ai-dlc-v2: 通知を持たず、版つきの状態をポーリングする

第 2 章 2.5 の `GameScreen.tsx` の引用が、ai-dlc-v2 の更新の作りです。サーバー側に通知のための経路や表は無く、`GET /api/games/:gameId/state` が毎回、`version` つきの投影を返します。

この選択は、Domain Design の ADR ではなく、Contract Design の決定として記録されています。`construction/u1-walking-skeleton/nfr-requirements/nfr-requirements-questions.md`（`aidlc/spaces/default/intents/261111-beer-game3-setup/` 配下）の 5 番目の問いは、「契約ではポーリング（定期的な取り直し）としました。週確定後 2 秒以内の反映が目標です（NFR3、仮の値）」と述べ、選択肢 B に「サーバーからの通知（Server-Sent Events）にする。Contract Design の決定（ポーリング）を変える」を置いています。取り直しの周期は 1 秒で、`performance-requirements.md` が出典として挙げています。実測の面では、`construction/build-and-test/test-results.md` に「週確定後の反映（実ブラウザ 5 画面 × 10 週）721 ミリ秒（閾値 2 秒）」の記録があります。

## 4.6 保持期間後の削除

### classic: 所有者別の削除

`apps/beer-game-ai-dlc-classic/src/retention/owner-deletion.ts`（85〜101 行）

```typescript
      case 'u2-session-continuity':
        await client.query(
          'DELETE FROM recovery_credentials WHERE participant_id IN (SELECT participant_id FROM participants WHERE game_id=$1)',
          [gameId],
        );
        await client.query(
          'DELETE FROM operation_audit WHERE session_id IN (SELECT session_id FROM sessions WHERE game_id=$1)',
          [gameId],
        );
        return;
      case 'u3-learning-view':
        await client.query('DELETE FROM export_packages WHERE game_id=$1', [gameId]);
        await client.query('DELETE FROM review_projections WHERE game_id=$1', [gameId]);
        await client.query('DELETE FROM observation_projections WHERE game_id=$1', [gameId]);
        await client.query('DELETE FROM learning_processed_events WHERE game_id=$1', [gameId]);
        await client.query('DELETE FROM learning_consumer_cursors WHERE game_id=$1', [gameId]);
        return;
```

読みどころ

- 所有者（`u1-walking-skeleton`、`u2-session-continuity`、`u3-learning-view`）ごとに、削除する表を手で列挙します。表が増えたら、ここへ足さないと削除漏れが起きます。
- 引用の範囲に `outbox_events` と `idempotency_records` はありません。ADR-008 が「削除対象に漏れがある」と記している点を、コードで確認できます。
- この `case` を動かすのが、SQS のキューと所有者別のワーカー（`SqsOwnerDeletionWorker` ほか、`src/retention/` の 5 ファイル 1,005 行）です。

### ai-dlc-v2: 外部キーの連鎖

`apps/beer-game-ai-dlc-v2/src/server/session/pg-store.ts`（935〜944 行）、`apps/beer-game-ai-dlc-v2/tests/u5/unit/structure.spec.ts`（92〜103 行）

```typescript
  async deleteGame(): Promise<void> {
    // 子の表は外部キーの on delete cascade で、この 1 文の中で消える。status の条件で二重に守る（NFR6.7）
    const result = await this.client.query(
      "delete from games where game_id = $1 and status = 'ended'",
      [this.gameId],
    );
    if (result.rowCount !== 1) {
      throw new Error('終了していないゲームは削除できません');
    }
  }
```

```typescript
  it('games(game_id) を参照する列は、すべて on delete cascade を持つ', () => {
    let found = 0;
    for (const { name, sql } of migrations) {
      for (const match of sql.matchAll(/references\s+games\s*\(\s*game_id\s*\)([^,\n]*)/gi)) {
        found += 1;
        expect(match[1], `${name}: ${match[0]}`).toMatch(/on delete cascade/i);
      }
    }
    // game_settings、participants、role_assignments、week_records、pipeline_slots、access_codes、
    // idempotency_records（U1）と operation_log_entries（U3）。表が増えたら、この数も増える
    expect(found).toBeGreaterThanOrEqual(8);
  });
```

読みどころ

- 削除は `delete from games …` の 1 文です。子の表が外部キーの連鎖で一緒に消えるため、表を足しても削除の処理は変わりません。
- `status = 'ended'` の条件で、終了していないゲームを誤って消さないよう二重に守ります（`rowCount !== 1` なら例外）。
- 構造の試験が、マイグレーションの SQL を正規表現で走査し、`games(game_id)` を参照する列がすべて `on delete cascade` を持つことを確かめます。classic では、表の追加と削除の列挙の同期が、人の注意に任されていました。ここでは試験が担います。

| 観点 | classic | ai-dlc-v2 |
| :--- | :--- | :--- |
| 削除の仕組み | SQS と所有者別ワーカーの Saga | 外部キーの連鎖（`delete from games`）と定期処理 |
| 保持に関わる表 | 8 表（`retention_policies`、`deletion_sagas` など） | 0 表 |
| コードの行数 | `src/retention/` 1,005 行（5 ファイル） | `src/server/retention/` 437 行（4 ファイル） |
| 外部の構成要素 | SQS、EventBridge、ECS タスク（`infra/main.tf`） | なし（アプリケーションの中の定期処理） |
| 削除の証跡 | ゲーム ID のダイジェストだけの受領記録（データベース） | 構造化ログ（`game_deleted`） |

ai-dlc-v2 の判断の根拠は、beer-game-ts の ADR-007（「所有者別の削除は、分散の整合性の問題を、自ら作っていた」）と、コードの構造から読み取れます。ai-dlc-v2 自身の `inception/domain-design/decisions.md` の ADR（6 つ）に、削除方式を扱うものはありません。削除の証跡の強さは同じではありません（データベースの受領記録と、ログ）。どちらが要件に合うかは、本記事では判断しません。

## 4.7 この章のまとめ

- 書き込みのロックの単位は同じ（`games` の行）ですが、classic はゲーム全体を読み書きし、ai-dlc-v2 は操作ごとに必要な行だけを読み書きして、待ちの上限（`lock_timeout`）を持ちます。
- classic の outbox は、配信（`OutboxDispatcher`）が未使用で、実際はイベントの記録と SSE の再送に使われます。ai-dlc-v2 は outbox を持たず、履歴を操作と同じ保存に入れ、画面の更新はポーリングです。
- 読み取りは、classic が「イベントからの再構築」で合計だけを返し、ai-dlc-v2 は「行から呼び出した人ごとに作る」ことで役割別も返し、非公開の規則を型の形で守ります。
- 削除は、classic の Saga（8 表、SQS）から、ai-dlc-v2 の外部キーの連鎖へ、構成要素が大きく減りました。
