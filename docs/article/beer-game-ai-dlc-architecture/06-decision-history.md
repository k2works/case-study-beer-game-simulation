---
type: Article
title: "第 6 章 設計判断の履歴"
description: "classic の ADR、beer-game-ts の ADR、ai-dlc-v2 の AI-DLC の成果物を、設計が変わった根拠として読む。"
tags: [article, architecture]
status: stable
generated: { by: claude-code, at: 2026-12-24T11:00:00Z }
---

# 第 6 章 設計判断の履歴

第 2 章から第 5 章で、classic と ai-dlc-v2 の作りの違いを、コードで読みました。本章は、その違いが「どの判断から来たか」を、文書で辿ります。引用は、ADR と AI-DLC の成果物からです。

## 6.1 3 つの記録の場所

| 実装 | 判断の記録 | 数 | 書かれた時期 |
| :--- | :--- | :--- | :--- |
| classic | `docs/adr/beer-game/001〜008` | 8 | 実装のあと（各 ADR が「実装済みの決定を事後に記録したもの」と述べる） |
| beer-game-ts（参考） | `docs/adr/beer-game-ts/001〜014` | 14 | 作り直しの開始と並行 |
| ai-dlc-v2 | `aidlc/spaces/default/intents/261111-beer-game3-setup/` の Domain Design の ADR 6 つ、各 Unit の設計の成果物、`project.md` の Corrections | 6 + 多数 | 実装の前と最中 |

```mermaid
flowchart LR
  A["classic の実装 (2026-10-28 から)"] --> B["classic の ADR 8 つ (事後の記録)"]
  B --> C["beer-game-ts ADR-001: 不足を列挙して作り直す"]
  C --> D["beer-game-ts の ADR 14 つ"]
  A --> E["v1 の要件"]
  E --> F["ai-dlc-v2 の Domain Design ADR 6 つ"]
  F --> G["Unit ごとの設計 → 実装 → 試験結果"]
  D -. 設計の参考 .-> F
```

図の読み方

- classic の ADR は実装のあとに書かれています。判断が実装を導いたのではなく、実装を後から説明した記録です。
- ai-dlc-v2 の判断は、実装の前の Domain Design に書かれ、各 Unit の設計と実装が、それを参照します。
- beer-game-ts の ADR は、ai-dlc-v2 の設計の参考です。コードは複製されていません。

### classic の ADR は事後の記録である

`docs/adr/beer-game/003-outbox-projection-over-event-sourcing.md`（16〜18 行）

```markdown
## ステータス

提案中（実装済みの決定を事後に記録したもの。レビュー待ち）
```

読みどころ

- 8 つの ADR のフロントマターは、`status: draft` です。承認された決定としては扱われていません。
- 事後の記録なので、「検討した代替案」より「なぜ今こうなっているか」の説明が中心になります。第 1 章で見たとおり、classic の設計の記録（`261027-beer-game-development` の Domain Design）と実装の間のずれ（`GameSession` / `SimulationEngine` / golden test）は、この構造の中で気づかれにくくなります。

## 6.2 判断 1: 永続化の形（outbox と投影）

### classic の ADR-003

`docs/adr/beer-game/003-outbox-projection-over-event-sourcing.md`（29〜36 行）

```markdown
## 決定

完全なイベントソーシングは採用しない。次の簡易形とする。

- 状態の正本は、セッションの断面（`sessions.state`）と、週ごとの結果・意思決定の行。
- 変更のたびにドメインイベントを `outbox_events` に追記し、`pg_notify` で通知する。
- 観察・振り返り・エクスポートは、イベントから作る投影（`LearningViewService`）で返す。データベース利用時は、リクエストのたびにイベント全件から再構築する。
- 開示の規則（寄与者が 2 未満の週は抑止、終了前は振り返りを返さない）は投影で強制する。
```

読みどころ

- 第 4 章のコード（`saveGame` の `outbox_events` と `pg_notify`、`learningFor` の全件再構築）と、ADR の記述が一致します。ADR は実装の正確な説明です。
- 「リクエストのたびにイベント全件から再構築する」と、ADR 自身が書いています。性能の限界を隠していません。
- ただし、第 4 章で読んだとおり、ADR が前提とする outbox の配信（`OutboxDispatcher`）は、`src/` から使われていません。

### beer-game-ts の ADR-001 が挙げた不足

`docs/adr/beer-game-ts/001-rebuild-as-beer-game2.md`（22〜29 行）

```markdown
beer-game（v1）は、ウォーキングスケルトン（U1）から U5 まで実装され、199 件のテストが通る状態にある。一方、`docs/` を正本として分析を整理する過程で、実装と要件・設計の間に、次の不足と差分が見つかった。

- 学習の主目的に関わる不足: 振り返りと出力が、役割別でなく全役割の合計だけ（US4.2、US4.3）
- 運用の前提の不足: ログとメトリクスが無い。`/health` がデータベースを確認しない。デプロイが未実装
// …
- 設計の偏り: ルールが `GameService` に集中し、ドメインは週次計算しか持たない。`api/app.ts` に機能が同居している
- 削除対象の漏れ（`outbox_events`、`idempotency_records`）
```

読みどころ

- 第 4 章で確かめた「CSV に `role` 列が無い」「`outbox_events` が削除対象から漏れる」「`GameService` にルールが集中する」が、そのままリストに並びます。3 つの不足は、独立した調査で、コードからも確認できました。
- 記録は「承認済み（2026-11-09、ユーザーの指示と、範囲・技術・既存の扱いの回答による）」で、classic の ADR の `draft` との違いが現れています。
- ADR-001 は、この不足を「後付けで直すより、要件と設計を改訂したうえで、最初から正しい構造で作るほうが、変更を楽に安全にできる状態に近づく」と判断しています（31 行目の趣旨）。

### ai-dlc-v2 の ADR-003 と ADR-004

`aidlc/spaces/default/intents/261111-beer-game3-setup/inception/domain-design/decisions.md`（37〜57 行）

```markdown
## ADR-003: ゲーム全体を 1 つの集約にする

- **Context**: 週の確定は、一度だけ、原子的に行う必要がある（FR9、NFR2）。1 ゲームの規模は小さい（50 週、4 役割、遅延の枠）。// …
- **Decision**: Game、GameSettings、DemandSeries、Participant、RoleAssignment、WeekRecord、PipelineSlot、OperationLogEntry を、1 つの集約（Game が集約の根）にする。週の確定は、集約を 1 回の保存で更新する。
- **Consequences**:
  - 良い点: 原子性と冪等性を、1 回の保存で保証できる。復元（FR12）が、集約を読み直すだけで済む。
  - 悪い点: 集約が大きいと、同じゲームへの同時操作で競合する。
// …
## ADR-004: 操作の履歴を集約の一部にする

- **Decision**: 履歴（OperationLogEntry）を GameSession の集約の一部にし、操作と同じ保存の中で残す。
- **Consequences**:
  - 良い点: 操作が成功したときだけ履歴が残り、失敗した操作の履歴が残らない。
- **Alternatives Rejected**:
  - 別の部品（AuditLog）に分け、非同期で残す案: 操作が成功して履歴が残らない、または失敗して履歴だけが残る可能性があり、追跡可能性が弱まる。却下。
```

読みどころ

- ADR-004 の決定は、第 3 章の `updateGame(update, expectedVersion, logs)` の必須の引数 `logs`、第 4 章の `operation_log_entries`、静的な試験 `append-only.spec.ts` として、コードと試験に届いています。決定から実装までを辿れます。
- 各 ADR に「良い点」「悪い点」「却下した案」があります。classic の ADR にある「ステータス・コンテキスト・決定・変更箇所」より、トレードオフが明示されます。
- ADR-003 の「悪い点」（集約が大きいと競合する）は、第 4 章の `games` の行の占有と `lock_timeout` の設計へつながります。

## 6.3 判断 2: 保持期間後の削除

### classic の ADR-008

`docs/adr/beer-game/008-retention-saga.md`（26〜33 行。長い行は、元の文のままではなく、行頭から読点までを引用し `// …` で続きを省略）

```markdown
## 決定

- 保持方針（`retention_policies`）を持ち、期限に達したゲームごとに削除の Saga（`deletion_sagas`）を開始する。
- コーディネーターが、所有者（`u1-walking-skeleton`、`u2-session-continuity`、`u3-learning-view`）ごとの SQS キューへ削除要求を送る// …
- 各所有者のワーカーが、自分のデータだけを冪等に削除し、完了通知を完了キューへ送る。
- 全所有者が完了した場合にだけ Saga を完了とする。// …
- 削除の証跡は、ゲーム ID のダイジェストだけを持つ受領記録（`deletion_receipts`）として一定期間残す。
- コーディネーターと所有者ワーカーは、EventBridge で定期起動する ECS タスクとする。
```

読みどころ

- 所有者別の Saga は、第 4 章の `owner-deletion.ts` の `case 'u1-…'` / `'u2-…'` / `'u3-…'` と対応します。
- ステータス欄に「削除対象に漏れがある」とあり、自らの欠陥を記録しています。これは beer-game-ts の ADR-001 のリスト（`outbox_events`、`idempotency_records`）と一致します。
- 「変更箇所」の欄が、実装のファイル（`src/retention/*`、`migrations/004_u4_retention.sql`、`infra/main.tf`）を列挙します。ADR からコードへ辿れます。

### beer-game-ts の ADR-007

`docs/adr/beer-game-ts/007-cascade-deletion-without-queues.md`（24〜30 行）

```markdown
## 決定

- すべての表が、`games(game_id)` への外部キー（`ON DELETE CASCADE`）を持つ。**`DELETE FROM games WHERE game_id = $1` の 1 回で、関連するデータがすべて消える。**
- 保持方針と、削除の進行（`retention_policies`、`deletion_runs`、`deletion_attempts`）、受領記録（`deletion_receipts`）は、証跡のため、`games` を参照せず、ゲーム ID のダイジェストだけを持つ。
- 削除は、EventBridge で 5 分ごとに起動する ECS タスクが、期限に達したゲームを検出して実行する。失敗は、最大 5 回、指数バックオフで再試行し、続けて失敗したら通知する。
- SQS、所有者別のワーカー、学習用のキュー、エクスポート用の S3 バケットは作らない。
- 削除の網羅は、**`game_id` 列を持つすべての表に、削除後に行が残らない**ことを、テストで確認する（表の一覧は `information_schema` から取得する）。
```

読みどころ

- 第 4 章で読んだ ai-dlc-v2 の `deleteGame` と構造の試験は、この決定の「連鎖削除」と「テストで網羅を確認する」を、同じ考え方で実装しています。ただし、ts は削除の証跡（受領記録）を表に残すのに対し、ai-dlc-v2 はログに残す、という違いがあります（第 4 章）。
- ai-dlc-v2 自身には、削除方式を決めた Domain Design の ADR がありません。判断は、beer-game-ts の ADR を参照する形で引き継がれたと読めますが、ai-dlc-v2 の文書が ADR-007 を参照している箇所は、本記事の範囲では確かめていません。

## 6.4 判断 3: 画面の更新（SSE とポーリング）

classic は ADR-004（`004-sse-version-notification.md`）で SSE を選びました。beer-game-ts も ADR-006（`006-sse-version-only.md`）で SSE を採用しています。ai-dlc-v2 だけが、ポーリングです。

`aidlc/spaces/default/intents/261111-beer-game3-setup/construction/u1-walking-skeleton/nfr-requirements/nfr-requirements-questions.md`（17 行目）

```markdown
画面が状態を取り直す周期の既定を、何秒にしますか？ 契約ではポーリング（定期的な取り直し）としました。週確定後 2 秒以内の反映が目標です（NFR3、仮の値）。
```

読みどころ

- ポーリングは、Domain Design の ADR ではなく、Contract Design の契約で決まり、NFR の問い（取り直しの周期）で具体化されました。決定の場所が、classic の SSE の ADR と違います。
- 同じ問いの選択肢 B は、「サーバーからの通知（Server-Sent Events）にする。Contract Design の決定（ポーリング）を変える」です。選択肢として検討され、既定が選ばれた記録です。
- 実測は `construction/build-and-test/test-results.md` にあり、週の確定後の反映が 721 ミリ秒（閾値 2 秒）と記されています。ただし、同じファイルの冒頭に「CI（GitHub Actions）では実行していない」とあり、この値は開発機での測定です。

## 6.5 判断を試験とコードに辿る

`project.md` の Corrections は、実装中に人が直した判断を、次の作業のガードレールとして残したものです。第 3 章の判定の順を例に、判断が記録から実装まで辿れることを確かめます。

`aidlc/spaces/default/memory/project.md`（108 行目、Corrections の 1 行）

```markdown
- 参加者の入力の判定の順は「占有 → 割当てと token の再検査 → 再送の照合 → 状態の検査」にする。入れ替えで失効した旧担当者が、以前に成功した識別子を再送しても 403 にするため（認可を再送の照合より先に置く）。
```

この判断を守る試験が、`apps/beer-game-ai-dlc-v2/tests/u3/features/replacement.spec.ts`（379〜400 行）にあります。

```typescript
  describe('NFR6.3 入れ替えと旧担当者の入力の競合', () => {
    it('Given 旧担当者が入れ替えの前に認可を通っていた / When 入れ替えのコミットの後に入力が占有を取る / Then 403 forbidden で decision は書かれない', async () => {
      const world = createWorld();
      const game = await world.startedGame();
      // 入口の認可を通った時点の Principal（入れ替えより前）
      const stale = await world.access.authenticate(game.players.retailer.token);
      expect(stale).not.toBeNull();
      await world.session.replaceAssignee(game.facilitator, game.gameId, 'retailer', {
        participantId: game.players.retailer.participantId,
        displayName: '新人',
      });
      await expectProblem(
        world.session.submitDecision(stale, game.gameId, 1, 'retailer', { quantity: 9 }, newKey()),
        'forbidden',
      );
```

```mermaid
flowchart LR
  R["project.md の Corrections: 判定の順"] --> C["game-session.ts の submitDecision の番号つきコメント"]
  C --> T["replacement.spec.ts: 旧担当者の入力は 403"]
```

図の読み方

- 判断の記録（Corrections）が、第 3 章で読んだ `submitDecision` のコメント（`// 2. 入口の認可のあとに入れ替えがコミットされた競合を防ぐ（NFR6.3）`）に、そのまま反映されています。
- 「修正をガードレールにする」という AI-DLC の考え方が、文書の更新と、コードのコメントと、試験の 3 か所に残ります。classic には、実装中の修正をこの形で残す仕組みを使った記録は、本記事の範囲では見つかりませんでした。
- 試験は、入れ替えの前に取った `Principal`（`stale`）で、入れ替えのあとに入力し、`forbidden` になることと、`decision` が書かれないことを確かめます。第 3 章の `recheckParticipant` の動きを、そのまま再現します。

## 6.6 設計の記録と実装のずれ

第 1 章で見た classic の設計の記録と実装のずれを、判断の履歴として整理します。

| 設計の記録（classic の Domain Design ADR-001） | classic の実装 | ai-dlc-v2 |
| :--- | :--- | :--- |
| `GameSession` が進行状態を所有する | `GameService`（メモリ上の `Game` を操作） | `GameSession`（`Store` の上） |
| 計算は `SimulationEngine`（外部依存なし） | 関数 `simulateWeek`（週・状態・版を持つ） | 関数 `computeWeek`（入出力に週・状態・版なし） |
| 計算規則を golden test で保護する | golden test なし | `golden-50-weeks.spec.ts` と別導出の `derive-golden.mjs` |

このずれは、classic の ADR が事後に書かれたこと（6.1）、設計の記録と実装のレビューが繋がっていなかったことの表れとして読めます。ai-dlc-v2 の Domain Design ADR-006 は、これを「前回の決定の引き継ぎ」として明示し、決定が実装へ届くことを、試験（golden test）で確認する形にしました。

## 6.7 この章のまとめ

- classic の ADR は、実装を事後に説明した記録で、`status: draft` です。実装を正確に説明しますが、設計の記録とのずれ（`GameSession` / `SimulationEngine` / golden test）は、この記録からは見えません。
- beer-game-ts の ADR-001 は、classic の不足を列挙し、作り直しを承認した記録です。
- ai-dlc-v2 の判断は、Domain Design の ADR（良い点・悪い点・却下した案）、Contract Design の契約（ポーリング）、`project.md` の Corrections（実装中の修正）に分かれて残ります。コードのコメントと試験から、記録へ辿れる箇所があります。
- 一方で、ai-dlc-v2 は、削除の方式を決めた ADR を自身では持たず、beer-game-ts の ADR-007 を参考にしたと読める状態です。判断の記録が完全ではないことも、記録しておきます。
