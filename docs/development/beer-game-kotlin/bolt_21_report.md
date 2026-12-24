---
type: Reference
title: "Bolt 21 終了報告 - 手がかりと判断メモ（Kotlin 版）"
description: "beer-game-kotlin の Bolt 21（Unit U7 体験シミュレーションの 5 つ目、最後）の結果。体験のプレイで、その立場のその週にだけ物語の手がかりを示し、発注に判断メモを付けられるようにした。判断メモはイベントに入れず周辺ストアに置き、終了後の振り返りに週の順で並べ、保持期限後の削除で消える。計画との違い、未実施、Living Documentation の判断を記録する。"
tags: [report]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-07T07:30:00Z }
---

# Bolt 21 終了報告（Kotlin 版）

| 項目 | 内容 |
| :--- | :--- |
| Bolt | B21（Unit U7 の 5 つ目、最後）。計画は [bolt_21_plan](./bolt_21_plan.md) |
| 実行の根拠 | ユーザーが計画とスキーマの変更（V010・V104）を承認（2026-12-07、「承認して完了まで進める」）。ステップごとの確認は省いた |
| 状態 | **実装は完了（単体・契約・受け入れ（H2）・`@ui`・静的検査・Kover が緑）。PostgreSQL の上の受け入れと統合テスト（GRANT の検査を含む）は、この環境に Docker が無いため未実行（PR の CI で確かめる）** |
| 仮説の結果 | **判断メモをイベントに入れずに、削除まで扱える → 成り立った。** 周辺ストア `decision_notes` を発注の追記と同じトランザクションで書き、`game_roots` の連鎖削除で消える |

## 成果

| 領域 | 内容 |
| :--- | :--- |
| ドメイン | `StoryCue(id, role, week)`（`@Term`「物語の手がかり」）と `StoryCueId`（`RETAILER_WEEK_4`・`WHOLESALER_WEEK_6`）、`ExperienceScenario.storyCues`・`storyCue`。`DecisionNote`（`@Term`「判断メモ」。前後の空白を除いて 1〜140 文字（コードポイント）、空はメモ無し）。`GameSettings.storyCues`（既定 true）と `showsStoryCues()`。`decisionNoteFor`（体験でないゲームのメモは `ValidationError.DecisionNoteNotAllowed`） |
| スキーマ | `V010__decision_notes.sql`（共通）: `decision_notes`（主キー ゲーム・役割・週、`game_roots` への連鎖削除、役割と週の `CHECK`）と `game_overview.story_cues`。`V104__decision_notes_roles.sql`（PostgreSQL）: 書き込みロールに読み書き、読み取りロールに SELECT。観察者・削除のロールには与えない |
| 永続化 | `PeripheralWrite.SaveDecisionNote`（置き換え。null は削除）と `PeripheralStore.decisionNotes`（`JdbcDecisionNotes`）。イベントの DTO は `storyCues` を切ったときだけ書く（既存のゴールデンは不変）。投影の読み取りで `story_cues` を `SettingsSummary.storyCues` に |
| アプリケーション | 保存（`saveDecision`）の任意の `note`: 形の検証は他の項目と一緒に集め、体験でないゲームの判定はゲームのストリームの設定から（同じトランザクション）。メモの行は追記したときだけ書く。冪等の本文にメモを含める（省略時は従来と同じ本文）。参加者のスナップショットに当週の `storyCue`（進行中・体験・手がかりを切っていない・自分の立場のときだけ）。振り返りの `experience.notes`（体験のゲームのときだけ周辺ストアを読む） |
| HTTP・契約 | `POST /experiences` の `storyCues`、保存の本文の `note`（422 の項目は `note`）、参加者の状態の `storyCue {id}`、振り返りの `experience.notes`。`openapi.yaml` に `StoryCueId`・`DecisionNote`。操作・エラーコードの一覧は変えていない |
| 他の実装 | TS 版: 契約テスト 152 件は変更なしで緑。CI の画面の受け入れは `@US7.3` も除外。Rust・Scala 版: 操作の表の変更なし。Rust の生成物を再生成した（差分なし） |
| 画面 | S12 に「その週の出来事（物語の手がかり）を表示する」（既定はオン。切ったときだけ `storyCues: false` を送る）。S13 に見出しつきの「今週の出来事」（`aria-live` にしない）と、発注の欄の下の「判断メモ（任意、140 文字）」（終了まで他の人に見えない旨と残りの文字数）。S15 の問いの前に「判断メモ」（立場を選ぶと週の順。メモが無ければ「判断メモはありません。」） |
| 受け入れ | `apps/beer-game-features/experience/story-cues-and-notes.feature`: `@api` 11 シナリオ（AC7.3.1〜7.3.5）、`@ui` 1 シナリオ。`experience-review.feature` に AC7.5.4 の `@api` 2 シナリオを足し、`@ui` の最終週の保存に判断メモを付けた |

## 確認結果

- `./gradlew check`（Docker が要る統合テストと PostgreSQL の受け入れを除く）: **成功**。detekt・PMD・ktlint の違反 0（ベースラインなし、`@Suppress` なし）、domain の Kover（100%）、契約テスト、`acceptanceTestH2`（255 件で失敗 0）、H2 の永続化の契約（判断メモの置き換え・削除・並び）。
- `./gradlew :domain:generateLivingDocs`: 用語集に「物語の手がかり」「判断メモ」が増えた（生成物を更新）。イベントは増えていない。
- Web: format・lint・typecheck・Vitest 264 件・build、`api:lint`、`api:check`（生成した型の差分 0）が成功。`@ui` 全 32 シナリオが Chromium で緑（ローカルの H2 のサーバー、要求の上限 10000）。
- TS 版: 契約テスト 152 件が緑。
- **未実行**: PostgreSQL（Testcontainers）の上の受け入れ・統合テスト（`RolePrivilegesSpec` の V104 の検査を含む）。PR の CI で確かめる。

## 計画との違い

| 項目 | 計画 | 実際 | 理由 |
| :--- | :--- | :--- | :--- |
| 体験でないゲームのメモの判定（判断項目 4） | 体験のゲームだけ | 判定はゲームのストリームから設定を読んで行う（投影でなく、追記と同じトランザクション）。空のメモ（null）はどのゲームでも受け付ける | 認可より前に投影を読むと、無資格の呼び出しにゲームの種別を明かしてしまう。ストリームは追記と同じ読み取りで、食い違わない |
| 冪等の本文（計画に無し） | — | メモを冪等の本文に含める。省略時の本文は従来と同じ | 同じキーで違うメモを送ったとき、別の要求として扱うため。既存のキーの記録を変えない |
| `StreamDef.replay` の公開範囲（計画に無し） | — | ファイル内に閉じていた関数を `internal` にした | メモの判定で、ゲームのストリームを再生するため |

## CI の失敗と根本の修正（PR #7）

性能の統合テスト（`PerformanceSpec` の B15/NF-P1）で、参加が 500（`app.internal`）を返して落ちた。B21 の変更とは関係しない既存の競合で、再実行では通る。

- **原因が見えなかった理由**: 永続化の失敗（`AppFailure.Persistence`）の 500 では、ログに失敗した操作も SQLSTATE も残っていなかった。ログの `message` に「永続化の失敗: 操作名 SQLSTATE（無ければ例外のクラス名）」を残すようにした（値を含みうる DB のメッセージは載せない）。性能テストは、失敗したときにサーバーの 5xx の要約を失敗の文に足す（`PostgresEnv.runApp`）。
- **根本原因**: 参加・復帰の回数の窓（`participation_attempts`）の `charge` は、行の作成（`ON CONFLICT DO NOTHING`。既存の行をロックしない）と加算の間に、新しい窓の最初の `charge` の掃除（`purge`）がこの窓の行を消しうる。窓の境目（計測では 1 分）をまたぐと、加算が 0 行になり「足した窓の行が読めない」で 500 になる。
- **修正**: 加算が行を見つけなければ、行を作り直して足す（3 回まで。尽きたら競合）。`AttemptStoreContract` に、加算の直前に別の接続で行を消して確定させる試験を足し、修正前に同じ失敗で落ちることを確かめた（H2 と PostgreSQL の両方で実行する契約）。

## 未実施・懸念

- PostgreSQL の上の受け入れ・統合テスト（CI で確認）。
- **手がかりの文は AI が書いた**（`storyCues.ts`。書籍の本文は引用せず、数字を含めない）。物語に沿っているかは人の確認を待つ。B20 の書籍の参考値の照合も、引き続き人に依頼している。
- 判断メモは出力（CSV・JSON）に含めていない（計画の範囲外。必要なら後の Bolt）。
- 判断メモの文字数は、H2 と PostgreSQL で数え方が違うので DB では制約していない。アプリケーションの検査（コードポイント）だけが守る。

## Living Documentation（apply-living-documentation の判断）

| 対象 | 判断 | 内容 |
| :--- | :--- | :--- |
| 用語集 | **生成** | `StoryCue`・`DecisionNote` に `@Term` を付け、`./gradlew :domain:generateLivingDocs` で用語集を更新した（`LivingDocumentationSpec` が不一致を検出する） |
| ドメインモデルの設計書 | **書く（根拠だけ）** | 「B21 での実装」の表（提案との違いと理由）、EV-G01 の手がかりの有無、API の表（`GET /experience` は作らなかった、`note`・`notes`）、テストの観点の行 |
| データモデル | **書く（判断だけ）** | 周辺ストアの表に `decision_notes`（長さを DB で制約しない理由、GRANT、連鎖削除）、マイグレーションの表に V010・V104。列の定義は DDL が正で、複製していない |
| UI 設計 | **書く（違いだけ）** | S15 の後に「B21 の実装と、上の設計との違い」 |
| API | **リンク** | 正本は `openapi.yaml`。設計書に項目の詳細を重ねない |
| 手がかりの文 | **コードを正にする** | 文の正本は `storyCues.ts`。数字を含まないことを単体テストで固定した。設計書の文例は設計時の記録 |
| 長さ・付けられるゲームの規則 | **コードとテストに置く** | `DecisionNote.of` と `decisionNoteFor` の KDoc、ドメインの単体テスト・性質テスト。文書には複製しない |
| ガイドツアー・図 | **書かない** | 受け入れの Gherkin（`story-cues-and-notes.feature`）が流れの読み物として足りる。新しい集約は無く、表は 1 つ（データモデルの周辺ストアの表で足りる） |
| 設計書とコードの複製 | **無し** | 設計書の表は判断と理由だけで、コードを写していない |

**点検（check）**: 手作業の一覧は、リリース計画・開発の索引・`docs/log.md` を更新した。新しいタグ・アノテーションの種類は足していない（`@Term` は既存）。Rust の生成物は再生成して差分が無いことを確かめた。

## 次の Bolt への引き継ぎ

- Unit U7（体験シミュレーション）の Bolt はこれで全部（B17〜B21）。Rust・Scala・TS 版は、契約の未実装の一覧で追いつく。
- 人に確認を依頼している: 手がかりの文（B21）、書籍の参考値の照合（B20）。結果で定数を直す。
