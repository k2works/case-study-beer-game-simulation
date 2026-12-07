---
type: Reference
title: "Bolt 18 終了報告 - みんなで体験（Kotlin 版）"
description: "beer-game-kotlin の Bolt 18（Unit U7 体験シミュレーションの 2 つ目）の結果。みんなで体験する部屋の作成、参加者の立場の選択、開始時の自動の割り当て、待っている立場の表示、途中からの自動への切り替え（EV-S11）。計画との違い、未実施、Living Documentation の判断を記録する。"
tags: [report]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-07T01:00:00Z }
---

# Bolt 18 終了報告（Kotlin 版）

| 項目 | 内容 |
| :--- | :--- |
| Bolt | B18（Unit U7 の 2 つ目）。計画は [bolt_18_plan](./bolt_18_plan.md) |
| 実行の根拠 | 計画と判断項目 13 件はユーザーが承認（2026-12-06、「承認、完了まで進める」）。ステップごとの確認は省いた |
| 状態 | **実装は完了（単体・契約・受け入れ（H2）・`@ui`・静的検査・Kover が緑）。PostgreSQL の上の受け入れと統合テストは、この環境に Docker が無いため未実行（CI で確かめる）** |
| 仮説の結果 | **複数の人の立場と自動の立場が混ざっても、確定は一度だけ → 成り立った。** 保存・代理入力・自動への切り替えのどれで人の入力がそろっても、同じ追記で `WeekCommitted`（`AUTO`）が 1 件だけ出る（`withAutoCommit` を共有）。スキーマは変えなかった |

## 成果

| 領域 | 内容 |
| :--- | :--- |
| ドメイン | `GameCommand.CreateExperienceRoom`（`GameCreated`・一次卸の `AutoPlayerAssigned`・`ObserverInvited`）、`GameCommand.ChooseRole`（参加者本人。一次卸は選べない）、`StartGame` で人のいない立場を `autoPolicy` の自動に（人の立場が 0 なら `game.no_human_role_in_experience`）、`SessionCommand.SwitchRoleToAuto` と `SessionEvent.RoleSwitchedToAuto`（EV-S11。最後の人の立場は `session.last_human_role`）。切り替えた立場への保存は `session.role_is_auto`。`GameSettings.autoPolicy`。出力の JSON に `autoSwitches` |
| 永続化・投影 | DTO の追加（`SettingsDto.autoPolicy`、`RoleSwitchedToAutoDto`）、golden に 1 行（追加だけ）。投影は `GameCreated`（部屋）と `RoleSwitchedToAuto` で `auto_roles` を書く。**DDL の変更なし** |
| アプリケーション・HTTP | `POST /experiences` の `mode: TOGETHER`（進行役の資格を Cookie、進行役の復帰コードと観戦用の招待コードを本文で一度だけ）、`PUT /games/{id}/my-role`（`chooseRole`）、`POST /sessions/{id}/roles/{role}/auto`（`switchRoleToAuto`）、参加者の `GET /sessions/{id}/state` に `waitingRoles`（体験のゲームだけ。名前だけ）。`CommandOutcome.facilitatorRecovery` を `extra` に一般化（読み取りは旧い名前も受ける） |
| 契約 | `openapi.yaml` に操作 2 つ、`mode`（`SOLO` は `perspective` 必須を `if/else` で表現）、応答の `invitationCode`・`invitationExpiresAt`、`waitingRoles`、エラー 2 種。業務の規則の 422（`errors` を持たない problem）を表す `RuleProblem` を足し、`chooseRole`・`switchRoleToAuto`・`saveDecision`・`setCommitMode`・`submitProxyDecision` の 422 に使った |
| 他の実装 | TS 版: `pending.ts` に 2 操作、エラーの一覧に 2 種、契約の操作数 28。CI の画面の受け入れは `@US7.2` も除外。Rust 版・Scala 版: 操作名の表に 2 行（実装はしていない） |
| 画面 | S12 に「みんなで体験する部屋を作る」、S04 体験のロビー（参加コード・観戦用の招待コード・立場ごとの参加者・開始の確認「〇〇は自動で進めます」）、準備中の S13 で立場の選択、S13 に「入力を待っている立場」、S06 に「〇〇を自動に切り替える」（確認つき） |
| 受け入れ | `apps/beer-game-features/experience/together-experience.feature`: `@api` 12 シナリオ（AC7.2.1〜7.2.6）、`@ui` 1 シナリオ |

## 確認結果

- `./gradlew :domain:check`: **成功**（detekt・PMD・ktlint の違反 0、domain の行 100%）。
- `./gradlew check -x :adapter-persistence:integrationTest -x :app:acceptanceTest`: Docker が要る `:app:integrationTest`（性能）以外は**成功**（契約テスト、`acceptanceTestH2` の全 `@api`、Kover）。
- Web: `npm run verify`（format・lint・typecheck・Vitest 244 件・build）、`api:lint`、`api:check` が成功。`@ui` 全 29 シナリオが Chromium で緑（ローカルの H2 のサーバー）。
- TS 版: 契約の操作とエラーの一覧のテスト（160 件）が緑。Rust 版: `metrics_http`（実 PostgreSQL が要る部分はスキップ）。Scala 版: 未実行（表に 2 行と、経路の正規化に 1 行）。
- **未実行**: PostgreSQL（Testcontainers）の上の受け入れ・統合テスト、Rust の表と契約の突き合わせ。CI で確かめる。

## 計画との違い

| 項目 | 計画 | 実際 | 理由 |
| :--- | :--- | :--- | :--- |
| 判断項目 2（作成者の参加） | 作成直後に「自分も参加する」ボタン | **作っていない**。作成者が遊ぶときは、別の端末・ブラウザで参加する | ブラウザセッションの Cookie が 1 つで、同じブラウザで参加すると進行役の資格を上書きする。別の設計（2 つの資格を持つ）が要る |
| 判断項目 3（一人で体験の `autoPolicy`） | 一人の体験も記録する | 記録しない（`null`） | 一人の体験は開始時に方針を使い切る。既存のイベントの形を変えない |
| 待っている立場の経路 | 計画の時点では `GET /experience` の想定もあった | `GET /sessions/{id}/state` の `waitingRoles` | 週の入力の状況と同じ読み取りに属する。`GET /experience` は手がかり（B21）と一緒に作る |
| 最後の人の立場 | 計画に無い | 切り替えを拒否する（`session.last_human_role`） | 全員が自動になると、誰も保存しないので週が進まない |
| `RoleSwitchedToAuto` のペイロード | `role`・`policy`・`fromWeek` | 切り替え後の `autoRoles` の全体を足した | 投影は他の行を読まないので、1 件のイベントから `auto_roles` を書けるようにした |
| 契約の 422 | 既存の `ValidationProblem` | `RuleProblem`（検証の誤り か 業務の規則）を足した | 業務の規則の 422 は `errors` を持たず、契約テストの適合の検査で外れた。B17 の `role_is_auto`・`scenario_requires_auto_commit` も同じ問題があった |
| 出力の `autoSwitches` の契約 | 契約に足す | 契約には足していない | 出力はファイル（`getExport` は本文のスキーマを持たない）。JSON の形はドメインのテストが固定する |

## 未実施・懸念

- PostgreSQL の上の受け入れ・統合テスト（CI で確認）。
- 作成者が同じブラウザで遊ぶ導線（上の表）。
- 観戦用の招待コードは作成の画面の遷移でだけ示す。再読み込みで消える（既存の招待の発行と同じく、再表示しない）。足りなければ、ロビーの招待の発行で新しく出す。
- 画面の文言（ロビーの案内、切り替えの確認）は AI の提案。書籍の本文は引用していない。

## Living Documentation（apply-living-documentation の判断）

| 対象 | 判断 | 内容 |
| :--- | :--- | :--- |
| イベントの一覧・用語集 | **生成** | `RoleSwitchedToAuto`（`@EventSpec` EV-S11）を注釈から `events.md`・`core-highlight.md` に生成（`./gradlew :domain:generateLivingDocs`。`LivingDocumentationSpec` が設計書の表との一致を検査）。Rust 版の生成物も再生成した |
| ドメインモデルの設計書 | **書く（根拠だけ）** | 「B18 での実装」の表（提案との違いと理由）、EV-S11 の行、EV-G13 の説明、API（提案）の表で `GET /experience` を B21 へ、`chooseRole` を追加 |
| データモデル | **書く（1 文）** | `auto_roles` を書くイベントが増えたこと。スキーマは変えていない |
| UI 設計 | **書く（違いだけ）** | S13 の節の後に「B18 の実装と、上の設計との違い」（立場の選択を準備中の S13 に置いた理由、作成者の参加の未実装） |
| API | **リンク** | 正本は `openapi.yaml`。設計書に経路の詳細を重ねない |
| ガイドツアー・図 | **書かない** | 受け入れの Gherkin（`together-experience.feature`）が流れの読み物として足りる。新しい集約・表は無い |
| 他の実装の操作名の表 | **重複（検証つき・一部なし）** | B17 と同じ。Scala 版の `OperationIds` には契約との突き合わせの検査が無い（B17 から持ち越し） |
| 設計書とコードの複製 | **無し** | 設計書の表は判断と理由だけで、コードを写していない |

**点検（check）**: `./gradlew :domain:generateLivingDocs` と Rust の `beergame-livingdoc generate` を再実行し、生成物が設計書の表と一致することを `LivingDocumentationSpec`・Rust の検査で確かめた。手作業の一覧は、リリース計画・開発の索引・`docs/log.md` を更新した。新しいタグ・アノテーションの種類は足していない。

## 次の Bolt への引き継ぎ

- B19（観戦）: 部屋の作成で出した招待は、既存の観察の画面（チーム合計）に入る。全立場を見せる公開範囲（`ALL_ROLES_LIVE`）はここで作る。
- B20（体験の振り返り）: 切り替えの履歴は `RoleSwitchedToAuto` が正本（出力の `autoSwitches`）。`decisionSources` の要否。
- 作成者が同じブラウザで遊ぶ導線（資格を 2 つ持つ設計）は、必要になった Bolt で判断する。
