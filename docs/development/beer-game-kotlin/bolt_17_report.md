---
type: Reference
title: "Bolt 17 終了報告 - 一人で体験（Kotlin 版）"
description: "beer-game-kotlin の Bolt 17（Unit U7 体験シミュレーションの 1 つ目）の結果。自動プレイヤー、体験シナリオ、一人で体験の作成（POST /experiences）、投影の V009、体験の入口（S12）とプレイの立場の表示。計画との違い、未実施、Living Documentation の判断を記録する。"
tags: [report]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-06T10:00:00Z }
---

# Bolt 17 終了報告（Kotlin 版）

| 項目 | 内容 |
| :--- | :--- |
| Bolt | B17（Unit U7 の 1 つ目。体験のウォーキングスケルトン）。計画は [bolt_17_plan](./bolt_17_plan.md) |
| 実行の根拠 | 計画と判断項目 12 件はユーザーが承認（2026-12-06、「承認」）。Step 1〜4 はステップごとに確認を受けた。V009 のマイグレーションは、決定カードでユーザーが「マイグレーションを足す」を選んだ。Step 5〜7 は、ユーザーの「最後まで進めて」に基づき、ステップごとの確認なしで進めた |
| 状態 | **実装は完了（単体・契約・受け入れ（H2）・`@ui`・静的検査・Kover が緑）。PostgreSQL の上の受け入れと統合テストは、この環境に Docker が無いため未実行（CI で確かめる）** |
| 仮説の結果 | **`simulateWeek` と 4 役割の `RoleMap` を変えずに、人と自動を混ぜた確定ができる → 成り立った。** 確定の直前に自動の役割の発注を埋めるだけで足りた。**「スキーマは変えない」は成り立たなかった**（状態の読み取りが投影から作られるため、投影の列が要った。V009） |

## 成果

| 領域 | 内容 |
| :--- | :--- |
| ドメイン | `AutoPlayerPolicy`（`PassThrough`・`RestoreInventory`。BR-19）、`ScenarioId`・`ExperienceScenario`（ラバーズ・ビール。BR-20）、`SettingsKind.Scenario`、`CreateExperience`（2 ストリームへの 1 回の追記）、`GameEvent.AutoPlayerAssigned`（EV-G13）、`autoRoles`、`completeDecisions()` で自動の役割を埋める。否定: 一次卸を立場に選べない、自動の役割へ代理入力できない、手動確定へ変えられない |
| 永続化・投影 | DTO の追加（旧いイベントは `scenario = null`・`autoRoles = 空` として読める）、golden に 1 行、`V009__game_overview_experience.sql`（`settings_kind` に `SCENARIO`、`auto_roles` 列）。N-1 の読み手は、新しいイベント `AutoPlayerAssigned` だけを「未知」として読めない（想定どおり。前方互換は無い） |
| アプリケーション・HTTP | `POST /api/v1/experiences`（`perspective`・`autoPolicy`）。体験者に参加者のブラウザセッションと復帰資格（Cookie）、進行役に復帰資格（本文 `facilitatorRecoveryCode`、一度だけ）。`GET /games/{id}/state` に `scenario`・`autoRoles`。出力の JSON の設定に `scenario` |
| 契約 | `openapi.yaml` に `createExperience`、`Perspective`・`AutoPlayerPolicy`・`AutoRoles`・`ScenarioId`、`SettingsKind` の `SCENARIO`、エラー 3 種。Kotlin の契約テスト（全経路の適合、全体の守り 413・429・500・503、要求の事例 5 件）が緑 |
| 他の実装 | TS 版: 未実装の一覧 `pending.ts` に `createExperience`、エラーの一覧に 3 種。Rust 版・Scala 版: 操作名の表に `createExperience`（実装はしていない） |
| 画面 | S12 `/experience`（立場 3 つと進め方を選び「一人ではじめる」）、S05 は体験シナリオのとき「あなたは 小売業者」とチェーン（自分・自動の立場）を示す、S01 に導線、設定の表示に「体験シナリオ: ラバーズ・ビール」 |
| 受け入れ | `apps/beer-game-features/experience/solo-experience.feature`: `@api` 10 シナリオ（AC7.1.1〜7.1.6）、`@ui` 1 シナリオ |

## 確認結果

- `./gradlew check -x :app:acceptanceTest -x :app:integrationTest -x :adapter-persistence:integrationTest`: **成功**。detekt・PMD・ktlint の違反 0（ベースライン・`@Suppress` なし）、`koverVerify` 緑（domain は行 100%）、`acceptanceTestH2` 緑（US7.1 の 10 シナリオを含む）。
- Web（`apps/beer-game-web`）: `format:check`・`lint`・`typecheck`・`test`（Vitest 235 件）・`build`・`api:lint`・`api:check`（生成物の差分 0）が成功。`@ui` 全 28 シナリオが Chromium で緑（ローカルの H2 のサーバー）。
- TS 版: 契約の操作とエラーの一覧のテスト 35 件が緑。Rust 版: 操作名の表の単体テスト 4 件が緑、`cargo fmt --check` が成功。Scala 版: 未実行（表に 1 行足しただけ）。
- **未実行**: PostgreSQL（Testcontainers）の上の受け入れ・統合テスト、Rust の `metrics_http`（表と契約の突き合わせ。実 PostgreSQL が要る）。CI で確かめる。

## 計画との違い

| 項目 | 計画 | 実際 | 理由 |
| :--- | :--- | :--- | :--- |
| スキーマ | 変えない | V009 を足した（ユーザーが承認） | 状態の取得が投影から作られ、`settings_kind` の検査制約が `KIT`・`CUSTOM` だけだった |
| 判断項目 9（状態の経路） | `GET /sessions/{id}/state` に `kind` と `autoRoles` | `GET /games/{id}/state` に `scenario`・`autoRoles`（`settingsKind` は既存の項目） | 設定の種別は、もともとゲームの状態が持つ。セッションの状態に重ねて持たせない |
| 判断項目 10（Rust 版） | 変更なし | 操作名の表に 1 行足した | Rust 版の `metrics_http` が、表と契約の操作の過不足を突き合わせていた（計画の調べ漏れ） |
| 進行役の資格 | 進行役の資格を本文で返す | 復帰資格だけを返す（ブラウザセッションは作らない）。進行役の操作は、復帰で得たセッションで行う | 一人の体験の画面は参加者として動く。セッションを 2 つ同時に持たせない |
| シナリオの ID | — | 投影は ID を持たず、`SCENARIO` から導く | シナリオが 1 つだけの間は列が要らない。増やすときに列を足す（[データモデル](../../design/beer-game-kotlin/data-model.md)） |
| 画面の進行役の復帰コード | 作成者の資格を保存する | S12 は作成後すぐプレイへ進み、進行役の復帰コードを画面に出していない | US7.1 の画面に進行役の操作が無い。みんなで体験（B18）で、入口の画面に出すかを決める |

## 未実施・懸念

- PostgreSQL の上の受け入れ・統合テスト、Rust の `metrics_http`（CI で確認）。
- デモ項目「24 週を遊び切って、振り返りで増幅を確認する」の**人の実操作**。自動では、AC7.1.6 の受け入れが 24 週を進めて終了と出力を確かめ、ドメインの golden が増幅（上流ほど注文の最大値が大きい）を確かめている。
- `WeekCommitted` の `decisionSources`（どの発注が自動だったか）は未実装。振り返り（B20）で要る。
- 画面の文言（立場の説明、進め方の名前）は AI の提案。書籍の本文は引用していない。

## Living Documentation（apply-living-documentation の判断）

| 対象 | 判断 | 内容 |
| :--- | :--- | :--- |
| イベントの一覧・用語集 | **生成** | `AutoPlayerAssigned`（`@EventSpec` EV-G13）、自動プレイヤーの方針・体験シナリオ（`@Term`、出典 BR-19・BR-20）は、コードの注釈から `events.md`・`glossary.md` に生成済み（`./gradlew :domain:generateLivingDocs`。`LivingDocumentationSpec` が差分を検査） |
| ドメインモデルの設計書 | **書く（根拠だけ）** | 提案と実装の違い（`Seat` でなく `autoRoles`、`RoleView` でなく `RoleState`、投影でシナリオの ID を持たない）と、その理由を「B17 での実装」の表に足した。コードの複製は書かない |
| データモデル | **書く** | V009 と `auto_roles` の形、シナリオの ID を導く制約。スキーマの判断は SQL から取り出せない |
| API | **リンク** | 正本は `openapi.yaml`。設計書に経路の表を重ねて書かない（ドメインモデルの「API（提案）」は提案のまま残す） |
| 画面 | **書かない** | S12・S13 の設計は [UI 設計](../../design/beer-game-kotlin/ui-design.md) にあり、実装との違いは本書の表だけに置く（設計書の画面イメージは、みんなで体験などを含む全体の目標として残す） |
| ガイドツアー | **書かない** | 体験の流れは、受け入れの Gherkin（`solo-experience.feature`）が読み物として足りる。`@GuidedTour` は足していない |
| 図 | **書かない** | 新しい集約・表は無い。既存の図（ER 図の `game_overview`）に列を 1 つ足しただけ |
| 他の実装の操作名の表 | **重複（検証つき・一部なし）** | 契約の操作は、TS 版の `pending.ts`・Rust 版・Scala 版の表に手で写している。TS 版（`operations.test.ts`）と Rust 版（`metrics_http`）は契約との過不足を検査するが、**Scala 版の `OperationIds` には契約との突き合わせの検査が無い**（不一致は `unknown` の操作名として現れるだけ）。検査の追加は Scala 版の作業として残す |
| 設計書とコードの複製 | **無し** | 設計書の Kotlin のコード片（`Seat` など）は提案として残り、実装の写しではない |

**点検（check）**: `./gradlew :domain:generateLivingDocs` を再実行し、生成物の差分が 0 であることを確かめた（再現性）。手作業の一覧は、リリース計画・ドキュメントの索引・`docs/log.md` の 3 つを本 Bolt で更新した。新しいタグ・アノテーションの種類は足していない。

## 次の Bolt への引き継ぎ

- B18（みんなで体験）: 進行役の復帰コードを入口の画面に出すか、作成者の端末にだけ進行役のセッションを持たせるか。`StartGame` の「空いた立場は自動」。
- B20（体験の振り返り）: `decisionSources` の要否、需要の開示。
