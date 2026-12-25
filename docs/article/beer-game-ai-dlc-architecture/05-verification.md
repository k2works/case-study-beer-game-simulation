---
type: Article
title: "第 5 章 検証"
description: "classic と ai-dlc-v2 の CI の構成、BDD の書き方、golden test、境界の検査を、ワークフローとテストの実コードで比べる。"
tags: [article, architecture]
status: stable
generated: { by: claude-code, at: 2026-12-24T11:00:00Z }
---

# 第 5 章 検証

本章は、どのように正しさを確かめているかを、CI のワークフローとテストのコードで比べます。数は第 1 章と同じ数え方（`it(` / `test(` を含む行）です。

## 5.1 CI の構成

### classic: `beer-game-u1.yml`

`.github/workflows/beer-game-u1.yml`（1〜11 行、40〜62 行）

```yaml
name: beer-game-u1
on:
  pull_request:
  push:
    branches: [main]
permissions:
  contents: read
  id-token: write
jobs:
  verify:
    runs-on: ubuntu-latest
# …
      - run: npm run format:check
      - run: npm run lint
      - run: npm run typecheck
      - run: npm run test:coverage
        env:
          GAME_TEST_DATABASE_URL: postgres://postgres:test@127.0.0.1:5432/beer_game_u5_test
          RETENTION_TEST_DATABASE_URL: postgres://postgres:test@127.0.0.1:5432/beer_game_u4_test
      - run: npx playwright install --with-deps chromium
      - run: npm run e2e:u1
      - run: npm run e2e:u5
  staging:
    if: github.ref == 'refs/heads/main'
    needs: verify
    environment: staging
    runs-on: ubuntu-latest
    steps:
      - run: echo "OIDC-authenticated rolling deployment is performed by the environment task"
  production:
    needs: staging
    environment: production
    runs-on: ubuntu-latest
    steps:
      - run: echo "Manual environment approval starts blue-green deployment and SLO bake"
```

読みどころ

- 検証は 1 つのジョブ `verify` に直列で並びます。書式、lint、型、カバレッジつきの試験、e2e の順です。PostgreSQL は `postgres:16-alpine`、Node.js は 22 です（ファイルの 14 行目、33 行目）。
- `staging` と `production` のジョブは、`echo` だけです。デプロイの実体は「環境のタスク」（`environment task`）にあり、このワークフローでは動きません。
- `ubuntu-latest` と、版つきのタグ（`actions/checkout@v4`）を使います。実行機の版は固定されていません。
- `id-token: write` は、OIDC でのデプロイを想定した権限ですが、`echo` のジョブは使いません。

### ai-dlc-v2: `beer-game3.yml`

`.github/workflows/beer-game3.yml`（59〜89 行の抜粋、263〜285 行）

```yaml
  verify:
    name: verify
    needs: [changes]
    if: needs.changes.outputs.relevant == 'true' && (github.event_name == 'pull_request' || github.event_name == 'push')
    runs-on: ubuntu-24.04
    timeout-minutes: 10
    services:
      postgres:
        image: postgres:18.6
# …
    steps:
      - uses: actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7.0.1
      - uses: actions/setup-node@949feb2413d6458794dcd2491c4babbbce0c15c1 # v7.1.0
        with:
          node-version: '26'
          cache: npm
          cache-dependency-path: apps/beer-game-ai-dlc-v2/package-lock.json
      - run: npm ci
      # 型検査、linter、formatter の検査、カバレッジつきの Vitest（行 80% を下回ったら失敗）
      - run: npm run verify
      # 本番の依存に、検証のための依存が含まれないこと（導入済みの木を、本番の依存だけに絞って調べる）
      - run: npm run verify:prod-deps
```

```yaml
  gate:
    name: gate
    needs: [changes, verify, e2e, a11y, load-smoke, load-main]
    if: always()
    runs-on: ubuntu-24.04
    timeout-minutes: 5
    steps:
      - uses: actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7.0.1
      - uses: actions/setup-node@949feb2413d6458794dcd2491c4babbbce0c15c1 # v7.1.0
        with:
          node-version: '26'
      # 判定は verification/ci/gate.ts（起動の種類 × relevant × 対象の branch × 各ジョブの結果）
      - run: node verification/ci/gate.ts
```

読みどころ

- ジョブは 7 つ（`changes`、`verify`、`e2e`、`a11y`、`load-smoke`、`load-main`、`gate`）です。`changes` が、変更が検証の対象か（`relevant`）を判定し、後続のジョブの実行の要否を決めます。
- 実行機（`ubuntu-24.04`）、PostgreSQL（`18.6`）、Node.js（`'26'`）、アクション（コミットの SHA）をすべて固定します。チームの方針（Node.js 26、PostgreSQL 18）が、そのままワークフローにあります。
- `gate` は `if: always()` で、全ジョブの結果を `verification/ci/gate.ts` に渡します。必須のチェックは `gate` の 1 つだけで、ジョブが「スキップされた」ことも判定の入力です。
- デプロイのジョブは、このワークフローにありません（`staging` と `production` の記述なし）。ai-dlc-v2 の CI は検証に専念しています。

```mermaid
flowchart LR
  subgraph classic[beer-game-u1.yml]
    V[verify: format, lint, typecheck, test:coverage, e2e] --> S[staging: echo]
    S --> P[production: echo]
  end
```

```mermaid
flowchart LR
  subgraph v2[beer-game3.yml]
    CH[changes] --> VF[verify]
    CH --> E2[e2e: 4 ブラウザ]
    CH --> AY[a11y]
    CH --> LS[load-smoke]
    CH --> LM[load-main]
    VF --> G[gate]
    E2 --> G
    AY --> G
    LS --> G
    LM --> G
  end
```

図の読み方

- classic は 1 本の直列で、末尾に（中身のない）デプロイの段があります。
- ai-dlc-v2 は、`changes` の後ろに 5 つの検証のジョブが並列に並び、`gate` に集まります。
- 負荷（`load-smoke`、`load-main`）とアクセシビリティ（`a11y`）は、ai-dlc-v2 にだけある合否の判定です。classic には、これに相当する CI のジョブがありません。同じ観点では比べられないため、数値の比較はしません。

### ワークフロー自体の試験

`apps/beer-game-ai-dlc-v2/tests/u6/unit/ci-workflow.spec.ts`（53〜60 行、88〜94 行）

```typescript
describe('シナリオ: 名前、起動、権限、シークレット', () => {
  it('ワークフローの名前とジョブの名前は固定（必須のチェックの設定に使う）', () => {
    expect(workflow.name).toBe('beer-game3');
    expect(Object.keys(jobs).sort()).toEqual(
      ['a11y', 'changes', 'e2e', 'gate', 'load-main', 'load-smoke', 'verify'].sort(),
    );
    expect(jobs.gate?.name).toBe('gate');
  });
```

```typescript
  it('実行機は ubuntu-24.04 に固定し、latest を使わない。作業ディレクトリは apps/beer-game-ai-dlc-v2', () => {
    for (const [name, job] of Object.entries(jobs)) {
      expect(job['runs-on'], name).toBe('ubuntu-24.04');
    }
    expect(raw).not.toMatch(/-latest/);
    expect(workflow.defaults?.run?.['working-directory']).toBe('apps/beer-game-ai-dlc-v2');
  });
```

読みどころ

- YAML のワークフローを、ユニットテストで検査します。ジョブの名前、実行機、権限、シークレットの参照の有無が、変更されると試験が落ちます。
- `gate` の判定そのもの（起動の種類 × 変更の有無 × 対象の branch × 各ジョブの結果）は、純粋な関数として `verification/ci/gate.ts` に書かれ、`tests/u6/unit/ci-gate.spec.ts` で検査されます。型の定義（`GateResults` と `JobResult`）が、判定の入力をそのまま表します。
- classic には、ワークフローの試験はありません。

## 5.2 受入条件から試験を書く

### ai-dlc-v2: 振る舞いを Given / When / Then の題にする

`apps/beer-game-ai-dlc-v2/tests/u1/features/week-confirmation.spec.ts`（29〜51 行）

```typescript
describe('週の確定（US1.5）', () => {
  describe('AC1.5.1 入力がそろっていなければ確定できない', () => {
    it('Given 第 1 週で小売店の発注数だけが未入力 / When 週の確定を要求する / Then 拒否され、未入力の役割として小売店を示す', async () => {
      const world = createWorld();
      const game = await world.startedGame();
      for (const role of ['factory', 'wholesaler1', 'wholesaler2'] as const) {
        await world.session.submitDecision(
          game.players[role].principal,
          game.gameId,
          1,
          role,
          { quantity: 4 },
          newKey(),
        );
      }
      const error = await expectProblem(
        world.session.confirmWeek(game.facilitator, game.gameId, 1, newKey()),
        'state',
      );
      expect(error.problem.missingRoles).toEqual(['retailer']);
      const snapshot = await world.store.readSnapshot(game.gameId);
      expect(snapshot?.game.currentWeek).toBe(1);
    });
  });
```

読みどころ

- `describe` の題がユーザーストーリー（US1.5）と受入条件（AC1.5.1）の番号を持ち、`it` の題が Given / When / Then です。設計の記録の受入条件から、試験の題へ辿れます。
- 試験は、本物の `GameSession` を、メモリ版の `Store`（`createWorld`）の上で動かします。HTTP を通さずに、集約の振る舞いを検査します。
- 拒否の確認だけでなく、「週が進んでいないこと」（`currentWeek` が 1 のまま）も確かめます。第 3 章の `confirmWeek` が、副作用を残さないことの検査です。

### classic: 英語の Given / When と、計算の試験

`apps/beer-game-ai-dlc-classic/tests/u1/simulation-engine.test.ts`（21〜31 行）

```typescript
describe('Given an active custom-series game, when week one is simulated', () => {
  it('advances exactly one week and version', () => {
    const result = simulateWeek(snapshot(), decisions, settings);
    expect(result.snapshot.week).toBe(2);
    expect(result.snapshot.version).toBe(2);
  });
  it('keeps deterministic results', () => {
    expect(simulateWeek(snapshot(), decisions, settings)).toEqual(
      simulateWeek(snapshot(), decisions, settings),
    );
  });
```

読みどころ

- `describe` の題が Given と When、`it` の題が Then に相当する書き方で、BDD の形に沿っています。
- 検査の対象は「週と版が 1 進む」「同じ入力で同じ結果」です。第 3 章で読んだとおり、`simulateWeek` が週と版の更新まで持つため、試験もそれを検査します。
- 期待値は、実装を呼んで比較する（`toEqual` で 2 回の結果を比べる）形が中心で、既知の系列の期待値と照らす試験は、この範囲にはありません。

## 5.3 golden test

### ai-dlc-v2: 別の考え方で導出した期待値と照らす

`apps/beer-game-ai-dlc-v2/tests/u2/fixtures/derive-golden.mjs`（1〜11 行）、`apps/beer-game-ai-dlc-v2/tests/u2/features/golden-50-weeks.spec.ts`（16〜38 行）

```javascript
// 50 週の golden test の期待値を、SimulationEngine とは別の考え方で導出する（BR8.3、Q2 の A）。
//
// 実装（src/server/domain/engine.ts）は「遅延の枠を前へ送る」状態機械として書かれている。
// この導出は、枠を持たず、週ごとの「流れの表」（受注・入荷・出荷・在庫・受注残）を直接引く。
//   - 入荷（r）: 工場は 2 週前の自分の生産要請、それ以外は 2 週前の上流の出荷。最初の 2 週は初期の枠（4）。
//   - 受注（o）: 小売店はその週の顧客需要、それ以外は 2 週前の下流の発注。最初の 2 週は初期の枠（4）。
//   - 在庫と受注残: 前週末の値 + 入荷 を、前週末の受注残 + 受注 に充てる。
// シナリオ: 顧客需要は週 1〜4 が 4、週 5 以降が 8。各役割は、その週に受けた注文の数をそのまま発注する。
//
// 使い方: node derive-golden.mjs           → golden-50-weeks.json を書く
//         node derive-golden.mjs --check   → 書かずに、保存済みのファイルと一致することを確かめる
```

```typescript
  it('Given 期待値の手計算による確認点 / Then 一致する（期待値の取り違えを防ぐ足場）', () => {
    // 週 1〜4: 全員が在庫 12・費用 600 のまま（入荷 = 出荷 = 4）
    expect(golden.weeks[0]?.teamCost).toBe(2400);
    expect(golden.weeks[3]?.teamCost).toBe(2400);
    // 週 5: 小売店は需要 8、入荷 4 → 在庫 12 + 4 - 8 = 8（費用 400）
    expect(golden.weeks[4]?.roles.retailer).toMatchObject({
      receipt: 4,
      ordersReceived: 8,
      shipped: 8,
      inventory: 8,
      weeklyCost: 400,
      cumulativeCost: 600 * 4 + 400,
    });
    // 週 6: 在庫 8 + 4 - 8 = 4（費用 200）
    expect(golden.weeks[5]?.roles.retailer).toMatchObject({ inventory: 4, weeklyCost: 200 });
  });

  it('導出の再現: derive-golden.mjs が、保存した期待値と同じものを作る（期待値は実装の出力のコピーではない）', () => {
    const output = execFileSync(process.execPath, [fileURLToPath(GOLDEN_SCRIPT), '--check'], {
      encoding: 'utf8',
    });
    expect(output).toContain('一致します');
  });
```

読みどころ

- 期待値は、実装（`engine.ts`）の出力をコピーしたものではありません。「枠を前へ送る」実装に対し、導出は「流れの表」から直接引く別の考え方で作り、2 つが一致することを確かめます。同じ誤解を 2 度書く危険を減らす作りです。
- 手計算の確認点（週 5 の小売店 `inventory: 8`、`weeklyCost: 400` など）が、コメントの式（`12 + 4 - 8 = 8`）と共に書かれています。導出スクリプトの誤りを人が見抜く足場です。
- `--check` の試験が、保存された期待値の JSON と導出の結果の一致を、試験の中で確かめます。第 1 章で読んだ ai-dlc-v2 の ADR-006（「既知の系列で 50 週の結果を検証できる」）の実体です。

### classic: 該当なし

`grep -rli golden apps/beer-game-ai-dlc-classic/tests` は何も返しません。classic の `tests/` に、50 週の既知系列で期待値と照らす試験はありません。classic の設計の記録（第 1 章）は「計算規則を golden test で保護する」と書いていましたが、実装には届いていません。

## 5.4 構造の検査

第 2 章と第 4 章で、ai-dlc-v2 の構造の試験を 2 つ読みました。

- `eslint.config.js` の `no-restricted-imports`（入口は `GameSession`、`Reporting`、`Retention` を import しない）
- `tests/u5/unit/structure.spec.ts` の「`games(game_id)` を参照する列は、すべて `on delete cascade` を持つ」

さらに、`tests/u3/unit/append-only.spec.ts` が「履歴だけを足す関数を公開しない」ことを静的に検査します（第 3 章の `updateGame` の `logs`）。いずれも、設計の規則をコードの形で検査する試験です。classic の `tests/` を `readFileSync` と `dependency` で検索した範囲では、ソースの依存の向きやスキーマの規則を検査する試験は見つかりませんでした（`tests/u5/edge-contract.test.ts` は `infra/main.tf` を読んで、配信経路の設定を検査します）。classic で境界を試験するのは、2 つの API プロセスを PostgreSQL の上で動かす統合試験です。

`apps/beer-game-ai-dlc-classic/tests/u5/multi-process.integration.test.ts`（71 行、228 行、514 行）

```typescript
describe.skipIf(!databaseUrl)('Given two independent API processes sharing PostgreSQL', () => {
// …
  it('When two tasks edit one decision version Then exactly one wins', async () => {
// …
  it('When two dispatchers race Then each committed outbox event is published at most once', async () => {
```

読みどころ

- 2 つの独立した API プロセスと共有の PostgreSQL を使い、意思決定の版の競合（`exactly one wins`）と、2 つの dispatcher の競合（`at most once`）を確かめます。ai-dlc-v2 にはない種類の試験で、classic が複数タスクの運用を前提にしていたことを示します。
- `describe.skipIf(!databaseUrl)` で、データベースの接続先がなければ全体を飛ばします。CI では `GAME_TEST_DATABASE_URL` を渡して実行します（5.1 のワークフロー）。ローカルでは、環境変数がないと実行されません。

## 5.5 数と閾値

| 観点 | classic | ai-dlc-v2 | 数え方 |
| :--- | :--- | :--- | :--- |
| 試験ファイル | 27 | 84 | 第 1 章の `find tests -type f \( -name '*.test.ts' … -o -name '*.spec.tsx' \) \| wc -l` |
| 試験の定義（行） | 189 | 838 | 同じ `find` の結果に `xargs grep -hE "^\s*(it\|test)(\.each\|\.skip\|\.only)?\("` を通して `wc -l` |
| カバレッジの閾値 | lines/functions/statements 80、branches 70 | lines 80 | 各 `vitest.config.ts` の `thresholds` |
| e2e | Playwright 3 ファイル 6 件（`tests/e2e`） | Playwright 5 ファイル 8 件（`verification/e2e`） | 第 1 章 |
| 負荷・アクセシビリティ | CI のジョブなし | `load-smoke`、`load-main`、`a11y` | ワークフロー |

試験の数の違いは、機能の範囲（classic の U1〜U5 と ai-dlc-v2 の U1〜U6）が異なるため、そのまま品質の差とは読めません。

### 実行して確かめたこと

ai-dlc-v2 の `npm run test:unit` を、Windows の開発機で実行しました。736 件のうち 733 件が成功し、3 件が失敗しました。失敗は次の 3 つです。

- `tests/u2/features/golden-50-weeks.spec.ts` の `derive-golden.mjs --check` の実行
- `tests/u3/unit/append-only.spec.ts` のファイルの検索（`file.endsWith('session/store…')` の `/` と、Windows のパス区切り `\` の不一致）
- `tests/u5/unit/structure.spec.ts`（期待値 `'access/session-gateway.ts'` に対して実際は `'access\\session-gateway.ts'`）

後ろの 2 つは、パス区切りの違いによる失敗として読み取れます。1 つ目は、原因を調べていません。CI は `ubuntu-24.04` で動くため、これらの失敗が CI の失敗を意味するとは言えません。classic の試験は、`node_modules` が無かったため、実行していません。実行結果の比較はできていません。

## 5.6 この章のまとめ

- CI は、classic が直列の 1 ジョブ（とデプロイの空の段）、ai-dlc-v2 が変更の判定 → 並列の検証 → `gate` の集約です。環境の版の固定も、ai-dlc-v2 だけが試験で守ります。
- 受入条件は、ai-dlc-v2 では `US` と `AC` の番号が試験の題に入り、Given / When / Then が日本語で書かれます。classic も英語で同じ形を取りますが、番号による辿りはありません。
- golden test は ai-dlc-v2 にだけあり、別の考え方で導出した期待値と照らします。
- 構造の規則（依存の向き、連鎖の削除、履歴の追記）を試験で守るのが ai-dlc-v2、複数プロセスでの競合を確かめるのが classic の特徴です。
