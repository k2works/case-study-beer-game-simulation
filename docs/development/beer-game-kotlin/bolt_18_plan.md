---
type: Plan
title: "Bolt 18 計画 - みんなで体験（Kotlin 版）"
description: "beer-game-kotlin の Bolt 18（Unit U7 体験シミュレーションの 2 つ目）のステップ計画。みんなで体験する部屋の作成、立場を選んで参加、開始時に空いた立場を自動に、待っている立場の名前の表示、立場の自動への切り替え。承認済み（2026-12-06）。"
tags: [plan]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-06T10:20:00Z }
---

# Bolt 18 計画 - みんなで体験

> **承認の状態について**: 判断項目 13 件とステップ計画は、**ユーザーが 2026-12-06 に承認しました**（指示: 「承認、完了まで進める」）。ステップごとの確認は省き、完了まで進めます。

## 概要

| 項目 | 内容 |
| :--- | :--- |
| Bolt | B18（[リリース計画](./release_plan.md)）。Unit U7 の 2 つ目。[B17](./bolt_17_plan.md)（一人で体験）の上に作る |
| 対象 | [US7.2](../../requirements/beer-game-ts/user_story.md) の AC7.2.1〜7.2.6 |
| 設計 | [ドメインモデル](../../design/beer-game-kotlin/domain-model.md) の「体験シミュレーション」と D12、[UI 設計](../../design/beer-game-kotlin/ui-design.md) の S12 → S04 → S13 |
| アプローチ | 既存のコードの改修。インサイドアウト。日本語 Gherkin（`@api`）→ ドメイン → 永続化・投影 → アプリケーション → HTTP・契約 → 画面。TDD |
| 仮説 | B17 の `autoRoles` と「人の役割がそろったら確定」の経路をそのまま使える。足すのは、準備中の体験のゲーム（部屋）、参加者が自分で立場を選ぶこと、開始時に空いた立場を自動にすること、途中で自動に切り替えることだけ。**スキーマ（DDL）は変えない** |
| 範囲外 | 観戦の盤面と公開範囲（B19。B18 の観戦用の招待は、既存の観察の画面に入る）、体験の振り返り（B20）、手がかりと判断メモ（B21）、自動から人への戻し（未決事項のまま）、Rust・Scala・TS 版の実装 |

## 判断項目（2026-12-06 承認）

| # | 項目 | 案 |
| :-: | :--- | :--- |
| 1 | 部屋の作り方 | 既存の `POST /experiences` の本文に `mode`（`SOLO` / `TOGETHER`。省略時 `SOLO`）を足す。`TOGETHER` は、シナリオの設定で**準備中**のゲームを作り、一次卸だけを `AutoPlayerAssigned(PassThrough)` にする。応答は、参加コード、観戦用の招待コード、進行役の資格（一度だけ） |
| 2 | 作成者の扱い | 作成者は進行役（開始・切り替えができる）。自分も遊ぶときは、参加コードで参加して立場を選ぶ（既存の参加と同じ）。画面は、作成直後に「自分も参加する」ボタンで、そのまま参加できるようにする |
| 3 | ほかの立場の自動の方針の保存 | S12 で作成時に選ぶため、`GameSettings` に `autoPolicy: AutoPlayerPolicy?` を足す（`GameCreated.settings` のペイロードの追加。旧いイベントは `null` として読める。B17 の `scenario` と同じ扱い）。一人の体験も同じ値を記録する |
| 4 | 観戦用の招待 | 作成と同じ追記で、既存の `ObserverInvited`（B9）を出す。招待の有効期限は既存の観察の招待と同じ。観戦の盤面は B19 で作るため、B18 では既存の観察の画面（チーム合計）に入る |
| 5 | 立場を選んで参加 | 新しい操作 `chooseRole`（`PUT /games/{gameId}/my-role`、本文 `role`）。参加者本人だけが、体験のゲームの準備中に、小売業者・卸売業者・ビール工場から選べる（イベントは既存の `RoleAssigned` / `RoleUnassigned`）。一次卸は `RoleNotPlayableInScenario`、体験でないゲームは `Forbidden`（従来どおり進行役が割り当てる）。進行役の `assignRole` も体験では一次卸を拒否する |
| 6 | 開始 | 既存の `startGame` を広げる。体験のゲームでは、人のいない立場ごとに `AutoPlayerAssigned(設定の autoPolicy)` を同じ追記で出す。人の立場が 0 なら、新しいエラー `NoHumanRoleInExperience`（422）で拒否し、理由を示す |
| 7 | 待っている立場（AC7.2.3） | 既存の `GET /sessions/{id}/state` の応答に、体験のゲームのときだけ `waitingRoles`（入力がまだの人の立場の名前の配列）を足す。`current_decisions` の行の有無だけから作り、値は読まない。体験でないゲームは、従来どおり件数（`submittedRoleCount`）だけ |
| 8 | 他の立場の値（AC7.2.4） | 新しい仕組みは足さず、既存の開示の規則のまま。否定テスト（参加者が他の立場の状態・意思決定を API で取れない、画面に出ない）を `@api` と単体で足す |
| 9 | 自動への切り替え（AC7.2.6） | 新しい操作 `switchRoleToAuto`（`POST /sessions/{sessionId}/roles/{role}/auto`）。進行役だけ、進行中か一時停止中、人の立場だけ。`session` ストリームに新しいイベント `RoleSwitchedToAuto`（`role`、`policy`、`fromWeek`）を足し、その週の確定から自動の発注を使う。その役割の人の保存は、既存の `RoleIsAuto` で拒否される。入力済みの値があれば、その週の確定では捨てる（自動の値を使う） |
| 10 | 切り替えた週の履歴 | 履歴の正本は `RoleSwitchedToAuto.fromWeek`。読み取りは、投影の `auto_roles`（V009 の JSON の列。形は変えない）を更新して状態に反映し、JSON の出力に `autoSwitches`（役割と週）を足す。表は足さない |
| 11 | 契約と他の実装 | 契約に `chooseRole`・`switchRoleToAuto`、`mode`、`waitingRoles`、`autoSwitches`、エラー 1 件を足す。B17 と同じく、TS の `pending.ts` と ERROR_CODES・契約テストの件数、Rust の `operations.rs`、Scala の `OperationIds`、web の `schema.d.ts`・`problems.ts` を同じ PR で直す。TS 版の画面の受け入れは `@US7.2` も除外する |
| 12 | 画面 | S12 に「みんなで体験する部屋を作る」。作成後は S04 ロビー（立場名で表示、一次卸は「自動（中継）」で固定、参加コードと観戦用の招待を表示）。参加者のロビーに立場の選択。作成者の「はじめる」は、人のいない立場を「〇〇は自動で進めます」と確認してから開始。S13 に「待っている立場」、作成者の画面に立場ごとの「自動に切り替える」 |
| 13 | 受け入れの置き場 | `apps/beer-game-features/experience/together-experience.feature`（`@US7.2`、`@api` 8 件程度、`@ui` 1 件: 部屋を作り、2 人が立場を選んで参加し、開始して第 1 週を確定する） |

## ステップ

各ステップの終わりに、テストの結果と差分を示し、次へ進みます（ゲート密度: 標準）。

1. **受け入れ（Red）**: `together-experience.feature` に AC7.2.1〜7.2.6 を日本語 Gherkin で書き、`@api` を Undefined → Failing にする。**シナリオの文言と例を、実装の前に人が確認する**
2. **ドメイン: 部屋と参加**: `CreateExperience` の `mode`、`GameSettings.autoPolicy`、`ObserverInvited` の同時発行、`ChooseRole`（否定: 一次卸、体験でないゲーム、開始後、本人以外）、`assignRole` の一次卸の拒否
3. **ドメイン: 開始と切り替え**: `startGame` の空いた立場の自動化と `NoHumanRoleInExperience`、`SwitchRoleToAuto` と `RoleSwitchedToAuto`、切り替えた週の確定で自動の発注を使う。性質テスト（切り替えても同じ入力からは同じ結果）
4. **永続化と投影**: `EventCodec`（`autoPolicy`、`RoleSwitchedToAuto`、旧いイベントの読み取り）、golden、N-1 互換。投影は `auto_roles` の更新と、待っている立場の問い合わせ（DDL の変更なし）
5. **アプリケーションと HTTP・契約**: `openapi.yaml` を先に書き、契約テストを Red にしてから実装する。型の再生成と、他の実装の一覧の更新（判断項目 11）
6. **画面**: S12 の部屋の作成、S04 の体験のロビー（立場の選択・開始の確認）、S13 の待っている立場と自動への切り替え。コンポーネントのテストを先に書く。`@ui` 1 件
7. **全検査と記録**: detekt・PMD・ktlint 違反 0、Kover、web の検査、受け入れ（H2）。終了報告（`bolt_18_report.md`）と Living Documentation、設計書（API の表の `GET /experience` を B21 へ移す、判断項目 7・9・10 の形）、`docs/log.md`

## 完了条件

- AC7.2.1〜7.2.6 の Gherkin が green（Undefined・Pending なし）
- 既存の受け入れ・単体・契約・N-1 互換のテストがすべて green（キット・カスタム・一人の体験の振る舞いは変わらない）
- 静的解析の違反 0 件（ベースラインなし、`@Suppress` なし）、ドメインのカバレッジ 100%
- デモ: 2 つのブラウザで部屋に参加し、立場を分けて第 1 週を確定する。待っている間は相手の立場の名前だけが見える。途中で 1 つの立場を自動に切り替えても、週が進む

## 更新履歴

| 日付 | 内容 | 更新者 |
| :--- | :--- | :--- |
| 2026-12-06 | 初版作成（承認待ち）。ユーザーの「マージして次の Bolt に進む」に基づく | claude-code/claude-opus-5-5 |
| 2026-12-06 | ユーザーが、判断項目 13 件とステップ計画を承認した（指示: 「承認、完了まで進める」） | user（記録: claude-code/claude-opus-5-5） |
