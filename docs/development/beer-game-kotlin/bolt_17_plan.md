---
type: Plan
title: "Bolt 17 計画 - 一人で体験（Kotlin 版）"
description: "beer-game-kotlin の Bolt 17（Unit U7 体験シミュレーションの 1 つ目。体験のウォーキングスケルトン）のステップ計画。シナリオ、自動プレイヤー、体験の作成と開始、人の立場だけでの自動確定、体験の入口とプレイの立場の表示。承認済み（2026-12-06）。"
tags: [plan]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-06T07:30:00Z }
---

# Bolt 17 計画 - 一人で体験

> **承認の状態について**: 判断項目 12 件とステップ計画は、**ユーザーが 2026-12-06 に承認しました**（指示: 「承認」）。各ステップの結果は、ステップごとに人が確認します。

## 概要

| 項目 | 内容 |
| :--- | :--- |
| Bolt | B17（[リリース計画](./release_plan.md)）。Unit U7（[Unit 定義](../../requirements/beer-game-ts/unit_definition.md)）の 1 つ目。体験のウォーキングスケルトン |
| 対象 | [US7.1](../../requirements/beer-game-ts/user_story.md) の AC7.1.1〜7.1.6 |
| 設計 | [ドメインモデル](../../design/beer-game-kotlin/domain-model.md) の「体験シミュレーション」と D12（案 A。2026-12-06 承認）、[UI 設計](../../design/beer-game-kotlin/ui-design.md) の S12・S13 |
| アプローチ | 既存のコードの改修。インサイドアウト。日本語 Gherkin（`@api`）→ ドメイン（自動プレイヤー、シナリオ、体験の作成）→ 永続化・投影 → アプリケーション → HTTP・契約 → 画面。TDD（Red → Green → Refactor） |
| 仮説 | `simulateWeek` と 4 役割の `RoleMap` を変えずに、確定の前に自動の役割の発注を埋めるだけで、人と自動を混ぜた確定ができる。スキーマは変えない（イベントのペイロードの追加だけ） |
| 範囲外 | みんなで体験（B18）、観戦（B19）、体験の振り返り（B20）、手がかりと判断メモ（B21）、Rust・Scala・TS 版の実装 |

## 判断項目（2026-12-06 承認）

| # | 項目 | 案 |
| :-: | :--- | :--- |
| 1 | 自動の役割の持ち方 | 設計書の `Seat` に置き換えず、**`SessionData` に `autoRoles: Map<Role, AutoPlayerPolicy>` を足す**（追加だけで、既存の `assignments: RoleMap<Set<ParticipantId>>` は変えない。自動の役割は空集合）。設計書は、この形に直す |
| 2 | 自動の発注の計算の場所 | 確定の直前（`completeDecisions()`）に、自動の役割の発注を `autoOrder(policy, RoleView)` で埋める。週ごとのイベントは出さない。手動の確定・自動確定のどちらも同じ経路を通る |
| 3 | 自動プレイヤーの方針の既定値 | `PassThrough` は受注と同数。`RestoreInventory` は目標在庫 12、調整率 0.5、**四捨五入**、結果は 0〜1000 に丸める。式は「受注 + 0.5 ×（12 − 週初の在庫 + 週初の受注残）」。発注済みで未着の分は考えない |
| 4 | シナリオの表し方 | `GameSettings` に `scenario: ScenarioId?` を足し、`kind()` は `scenario` があれば `SettingsKind.Scenario(id)` を返す（需要系列がキットと違っても `Custom` にしない）。シナリオの値は `ExperienceScenario.LOVERS_BEER` の定数から作り、利用者は変えられない |
| 5 | イベントの追加 | `GameCreated.settings` に `scenario`、`SessionStarted` に `autoRoles`、`game` ストリームに `AutoPlayerAssigned`（EV-G13）を足す。**旧いイベントは `scenario = null`・`autoRoles = 空` として読める**（アップキャスト不要）。golden と N-1 互換ジョブで確かめる |
| 6 | 作成と開始を 1 回に | 新しいコマンド `CreateExperience` を、`startGame` と同じく 2 ストリームへの原子的な追記にする（`GameCreated`・`ParticipantJoined`・`RoleAssigned`・`AutoPlayerAssigned` × 3・`GameStarted` と、`SessionStarted`） |
| 7 | 資格 | 作成者には、参加者のブラウザセッション（その立場を操作する）と、進行役の資格（応答の本文で一度だけ返す。B5 と同じ）を発行する。一人の体験では、画面は参加者として動く |
| 8 | 確定方式 | シナリオのゲームは `CommitMode.AUTO` で作り、`SetCommitMode(MANUAL)` を `ScenarioRequiresAutoCommit` で拒否する |
| 9 | 経路（契約） | `POST /api/v1/experiences`（本文: `perspective`、`autoPolicy`。応答: `gameId`、`versions`、進行役の資格）。状態の取得は既存の `GET /sessions/{id}/state` に `settings.kind = SCENARIO` と `autoRoles` を足す |
| 10 | 他の実装への影響 | 契約に操作を足すと、TS 版の契約テスト（未実装の一覧 `pending.ts`）と Scala 版の `OperationIds` に影響する。**同じ PR で、TS 版の未実装の一覧に `createExperience` を挙げ、Scala 版の対応表に足す**。Rust 版は経路の網羅の検査が無いため、変更なし |
| 11 | 画面 | S12 `/experience`（立場と自動の方針を選んで「一人ではじめる」）、S13 は既存の S05 を `settings.kind = SCENARIO` のときに立場名（小売業者・卸売業者・ビール工場）と「一次卸（自動）」の表示に切り替える。S01 に「物語の立場で体験する」の導線を置く |
| 12 | 受け入れの置き場 | `apps/beer-game-features/experience/solo-experience.feature`（`@US7.1`、`@api` 6 件、`@ui` 1 件） |

## ステップ

各ステップの終わりに、テストの結果と差分を示し、次へ進みます（ゲート密度: 密）。

1. **受け入れ（Red）**: `solo-experience.feature` に AC7.1.1〜7.1.6 を日本語 Gherkin で書き、`@api` を Undefined → Failing にする。**シナリオの文言と例を、実装の前に人が確認する**
2. **ドメイン: 自動プレイヤー**: `AutoPlayerPolicy`・`RoleView`・`autoOrder` を TDD で。性質テスト（決定性、0〜1000 に収まる、`PassThrough` は受注と同数）と、増幅の golden（一人で小売業者、ほかは `RestoreInventory`、人は毎週受注と同数 → 上流ほど注文の最大値が大きい。`PassThrough` だけなら注文の最大値は 8 を超えない）
3. **ドメイン: シナリオと体験の作成**: `ScenarioId`・`ExperienceScenario`・`SettingsKind.Scenario`、`CreateExperience`（2 ストリーム）、`autoRoles`、`completeDecisions()` で自動の役割を埋める。`DISTRIBUTOR` に人を割り当てられない、`MANUAL` を拒否する、の否定テスト
4. **永続化と投影**: `EventCodec`（新しい項目と、旧いイベントの読み取り）、golden の追加、N-1 互換ジョブ。投影は、状態の `kind` と自動の役割を載せる（新しい表は作らない）
5. **アプリケーションと HTTP・契約**: `openapi.yaml` に `createExperience` と `SCENARIO`・`autoRoles` を先に書き、契約テストを Red にしてから実装する。型を再生成する。TS 版の `pending.ts`・Scala 版の `OperationIds` を更新する
6. **画面**: S12 と、S05 の体験の表示（S13）、S01 の導線。コンポーネントのテストを先に書く。`@ui` 1 件（小売業者を選んで第 1 週を確定し、第 2 週へ進む）
7. **全検査と記録**: detekt・PMD・ktlint 違反 0、Kover、web の format・lint・typecheck・テスト、受け入れ（H2 と PostgreSQL）。終了報告（`bolt_17_report.md`）、設計書の更新（判断項目 1 の形）、`docs/log.md`

## 完了条件

- AC7.1.1〜7.1.6 の Gherkin が green（Undefined・Pending なし）
- 自動プレイヤーの性質テストと増幅の golden が green
- 既存の受け入れ・単体・契約・N-1 互換のテストがすべて green（キット・カスタムのゲームの振る舞いは変わらない）
- 静的解析の違反 0 件（ベースラインなし、`@Suppress` なし）
- デモ: 体験の入口で小売業者を選び、24 週を遊び切って、役割別の振り返り（既存の S08）で増幅を確認できる

## 更新履歴

| 日付 | 内容 | 更新者 |
| :--- | :--- | :--- |
| 2026-12-06 | 初版作成（承認待ち）。ユーザーの「それで進めて」（実装の進め方の案への合意）に基づく | claude-code/claude-opus-5-5 |
| 2026-12-06 | ユーザーが、判断項目 12 件とステップ計画を承認した（指示: 「承認」） | user（記録: claude-code/claude-opus-5-5） |
| 2026-12-06 | 実装を完了。結果と計画との違いは [終了報告](./bolt_17_report.md) | claude-code/claude-opus-5-5 |
