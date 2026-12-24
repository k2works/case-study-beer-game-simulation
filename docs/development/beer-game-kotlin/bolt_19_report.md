---
type: Reference
title: "Bolt 19 終了報告 - 観戦（Kotlin 版）"
description: "beer-game-kotlin の Bolt 19（Unit U7 体験シミュレーションの 3 つ目）の結果。みんなで体験の部屋で観戦の公開範囲「全立場を見せる」を選べるようにし、観戦者が 4 つの立場の在庫・受注残・直近の注文と注文の推移を見る。計画との違い、未実施、Living Documentation の判断を記録する。"
tags: [report]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-07T04:00:00Z }
---

# Bolt 19 終了報告（Kotlin 版）

| 項目 | 内容 |
| :--- | :--- |
| Bolt | B19（Unit U7 の 3 つ目）。計画は [bolt_19_plan](./bolt_19_plan.md) |
| 実行の根拠 | 最初の計画はユーザーが差し戻し（CI を全部緑にしてから）。develop の CI を [PR #4](https://github.com/k2works/case-study-beer-game-simulation/pull/4) で全部緑にし、直した計画をユーザーが承認（2026-12-07、「承認して完了まで進める」）。ステップごとの確認は省いた |
| 状態 | **実装は完了（単体・契約・受け入れ（H2）・`@ui`・静的検査・Kover が緑）。PostgreSQL の上の受け入れと統合テストは、この環境に Docker が無いため未実行（PR の CI で確かめる）** |
| 仮説の結果 | **既存の観察の経路と、週結果の読み取りモデルだけで観戦が成り立つ → 成り立った。** 新しい操作・投影・イベント・スキーマ（DDL）の変更は無い。観察者用の接続の権限も変えていない |

## 成果

| 領域 | 内容 |
| :--- | :--- |
| ドメイン | `DisclosurePolicy.ALL_ROLES_LIVE`。部屋の作成だけが受ける `ExperienceDisclosure`（`TEAM_TOTAL` / `ALL_ROLES_LIVE`）と `CreateExperienceRoom.disclosure`。カスタム条件で選べる値の一覧（`CUSTOM_DISCLOSURES`）から `ALL_ROLES_LIVE` を外した |
| アプリケーション | 開示の純粋関数 `Disclosure.forObservation(head, rows)`。`ALL_ROLES_LIVE` のときだけ、立場ごとの在庫・受注残・直近の注文・自動か（`roles`）、確定した週の自分の注文（`history`）、入力済みの人の立場（`submittedRoles`。進行中だけ）を足す。受けた注文を出さないことを性質テストで固定 |
| HTTP・契約 | `POST /experiences` の `disclosure`（みんなで体験だけ。一人で体験に付けると 422、`NONE` は 422）。`GET /games/{id}/observation` の応答に任意の `roles`・`history`・`submittedRoles`。`openapi.yaml` に `ExperienceDisclosure` と観戦の型。操作・エラーの一覧は変えていない |
| 他の実装 | TS 版: 契約テストは変更なしで緑。CI の画面の受け入れは `@US7.4` も除外。Rust・Scala 版: 操作の表の変更なし |
| 画面 | S12 に「観戦の公開範囲」の選択。S07 で `roles` があるときだけ観戦の表示（`SpectateView`）: 立場ごとのカード、入力の状況、注文の推移（表とグラフの切り替え）、文字を大きくする切り替え。取得の間隔は 1 秒（観察は 3 秒のまま） |
| 受け入れ | `apps/beer-game-features/experience/spectate-experience.feature`: `@api` 12 シナリオ（AC7.4.1〜7.4.5）、`@ui` 1 シナリオ（参加者が第 1 週を保存すると、2 秒以内に観戦の画面が第 2 週になる） |

## 確認結果

- `./gradlew check`（Docker が要る統合テストと PostgreSQL の受け入れを除く）: **成功**。detekt・PMD・ktlint の違反 0（ベースラインなし、`@Suppress` なし）、domain の Kover、契約テスト、`acceptanceTestH2` の全 `@api`（47 フィーチャーのスイートで失敗 0）。
- `./gradlew :domain:generateLivingDocs`: 生成物に差分なし（イベントは増えていない）。
- Web: `npm run verify`（format・lint・typecheck・Vitest 250 件・build）、`acceptance:dry-run` が成功。`@ui` 全 30 シナリオが Chromium で緑（ローカルの H2 のサーバー）。
- TS 版: 契約テスト 152 件が緑。
- **未実行**: PostgreSQL（Testcontainers）の上の受け入れ・統合テスト。PR の CI で確かめる。

## 計画との違い

| 項目 | 計画 | 実際 | 理由 |
| :--- | :--- | :--- | :--- |
| 体験以外での拒否（判断項目 1） | ドメインで検証して拒否 | **型で表した**（`ExperienceDisclosure` と `CUSTOM_DISCLOSURES`）。新しいエラーは無い | 選べる場所が部屋の作成だけなので、作れない組み合わせを持たせない方が単純 |
| 役割別の値（判断項目 4） | 最後に確定した週の在庫・受注残・発注 | 在庫・受注残は役割の現在の状態（最後の確定の後）、注文は「直近の注文（第 N 週）」として最後に確定した週の値。自動の立場かどうかも返す | 画面で「一次卸（自動）」と出すため。入力中の値は出さない |
| S14 の経路（判断項目 8） | `/games/:id/spectate`（UI 設計） | S07 `/games/:id/observation` の中の切り替え | 観戦者は観察の招待から入るので、経路を分けると分岐が増えるだけだった |
| 入力の状況 | 入力済みの立場の名前 | 人の立場だけ「入力済み・入力中」。自動の立場は出さない。終了後は出さない | 自動の立場は確定のときに計算され、入力を待たない |
| `@api` の数（判断項目 11） | 8 件程度 | 12 件 | 一人で体験に付けた場合、`NONE`、カスタム条件、参加者の 403 などの否定を分けた |
| `@ui` のステップ | 新しく書く | 参加と開始は B18 のステップをそのまま使った（フィーチャーの文言を合わせた） | 同じ操作のステップを重ねない |

## 未実施・懸念

- PostgreSQL の上の受け入れ・統合テスト（CI で確認）。
- 同じサーバーに `@ui` を 1 分以内に続けて流すと、接続元ごとの要求の上限（1 分 600 件）に当たる。CI は毎回サーバーを起動するので当たらない（全 30 件で約 23 秒）。観戦の 1 秒の取得で要求は増えたので、`@ui` が増えたら上限の設定を見直す。
- 大人数の観戦の性能は計測していない（計画どおり範囲外）。
- 画面の文言（公開範囲の説明、観戦の注記）は AI の提案。書籍の本文は引用していない。

## Living Documentation（apply-living-documentation の判断）

| 対象 | 判断 | 内容 |
| :--- | :--- | :--- |
| イベントの一覧・用語集 | **生成（差分なし）** | イベントは増えていない。`./gradlew :domain:generateLivingDocs` を再実行し、差分が無いことを確かめた。Rust の生成物も対象外 |
| ドメインモデルの設計書 | **書く（根拠だけ）** | 「B19 での実装」の表（提案との違いと理由）、API の表の `GET /spectate` を「既存の観察を広げた」に直した |
| UI 設計 | **書く（違いだけ）** | S14 の節の後に「B19 の実装と、上の設計との違い」（S07 の中の切り替え、直近の注文、入力の状況） |
| データモデル | **書かない** | スキーマも、読み取りモデルの書き方も変えていない |
| API | **リンク** | 正本は `openapi.yaml`。設計書に項目の詳細を重ねない |
| 需要を見せない規則 | **コードとテストに置く** | 根拠は `Observation.kt` の KDoc、固定は性質テスト（受けた注文を変えても出力が同じ）と `@api` の否定シナリオ。文書には複製しない |
| ガイドツアー・図 | **書かない** | 受け入れの Gherkin（`spectate-experience.feature`）が流れの読み物として足りる。新しい集約・表は無い |
| 設計書とコードの複製 | **無し** | 設計書の表は判断と理由だけで、コードを写していない |

**点検（check）**: 手作業の一覧は、リリース計画・開発の索引・`docs/log.md` を更新した。新しいタグ・アノテーションの種類は足していない。

## 次の Bolt への引き継ぎ

- B20（体験の振り返り）: 需要の開示はここで行う。観戦の推移（`history`）と同じく、確定した週の注文から組み立てられる。
- 観戦の取得の間隔（1 秒）と要求の上限の関係は、利用者が増えたら見直す。
