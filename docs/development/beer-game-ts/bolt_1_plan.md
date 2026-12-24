---
type: Plan
title: "Bolt 1 計画 - 基盤と縦の最小（ウォーキングスケルトン）"
description: "Bolt 1（基盤と縦の最小）のステップ計画。ゴール、仮説、対象の受入条件、承認の項目、TDD のステップとゲート、完了条件。承認済み（2026-11-10）。"
tags: [plan]
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-09T09:44:50Z }
verified:
  - { by: human:kakimomokuri, at: 2026-11-11T01:09:15Z }
---

# Bolt 1 計画 - 基盤と縦の最小（ウォーキングスケルトン）

## 概要

| 項目 | 内容 |
| :--- | :--- |
| Bolt | B1（[リリース計画](./release_plan.md)） |
| Unit | U1 ウォーキングスケルトン（前半） |
| 所要（計画） | 2 稼働日 |
| ゲート密度 | **密**（ステップごとに、人が検証する） |
| テスト戦略 | Comprehensive（`simulateWeek`、集約、永続化）、Standard（その他） |
| 状態 | **承認済み（2026-11-10）。実装完了。人のゲート承認（全 10 ゲート）は未実施。[終了報告](./bolt_1_report.md)** |

### ゴール

キット準拠のゲームを、**作成 → 参加 → 役割の割り当て → 開始 → 入力 → 確定 → 状態の表示**まで、**ローカルで**、実 PostgreSQL、構造化ログ、`/ready`、層の lint、役割別の週結果の保存つきで、縦に通す。

### 確認したい仮説

1. `Game` と `Session` の集約の粒度、層の構造（ポートとアダプター）は、妥当か（[ADR-003](../../adr/beer-game-ts/003-ports-and-adapters-with-lint.md)、[ADR-004](../../adr/beer-game-ts/004-separate-game-and-session-aggregates.md)）。
2. Node 26 / TypeScript 6.0 / PostgreSQL 18 の組み合わせで、ツール（Vitest 5、ESLint 10、Vite 8、Playwright）が問題なく動くか（[ADR-013](../../adr/beer-game-ts/013-tech-stack-versions.md)）。
3. AI の出力の質は、どの密度の承認ゲートが要るか（以降の Bolt のゲート密度を決める）。

### 対象の受入条件

| ストーリー | 受入条件 | 備考 |
| :--- | :--- | :--- |
| US1.1 | AC1.1.1、AC1.1.2 | キット準拠の作成。**無効な需要系列は、対象週と修正内容を示す** |
| US1.2 | AC1.2.1、AC1.2.2、AC1.2.3、AC1.2.5 | 1 役割 1 人（共同担当は B5）。受付終了のコードの拒否 |
| US2.1 | AC2.1.1、AC2.1.2、AC2.1.3 | 役割別の状況。他役割・将来需要は開示しない |
| US2.2 | AC2.2.1、AC2.2.2 | 数量の保存と検証（共同入力は B5） |
| US2.3 | AC2.3.1〜AC2.3.5 | 手動の確定、一回性、障害時の原子性、決定論、**役割別の週結果の保存** |
| US6.1 | AC6.1.1、AC6.1.2、AC6.1.4 | 構造化ログ、エラーの記録、`/ready`（メトリクス AC6.1.3 は B11。[B2 計画](./bolt_2_plan.md)の判断項目 6） |

### 範囲外（後続の Bolt）

CI/CD とステージング（B2）、役割別の振り返りの画面（B3）、停止・再開・代理入力・復帰・資格の失効（B4）、共同担当（B5）、カスタム条件（B6）、自動確定（B7）、観察者（B8）、出力（B9）、削除（B10）。

---

## 人の判断が要る項目（着手前の承認）

| # | 項目 | 内容 | 提案 |
| :--- | :--- | :--- | :--- |
| 1 | **ローカルの Node.js を 26 にする** | 現在は 24.11.0。`nvm` で 26 を入れ、`.nvmrc` で固定する（環境の変更） | 承認をお願いします。`nvm install 26` はこちらで実行できます |
| 2 | **新しい依存関係の導入** | `node-pg-migrate`（マイグレーション）、`react-router`（URL ルーティング）、`fast-check`（プロパティベーステスト） | 3 件とも、[技術スタック](../../design/beer-game-ts/tech-stack.md) で導入を推奨したもの。承認をお願いします |
| 3 | **新規ファイルの作成** | `apps/beer-game-ts/` の一式（`package.json`、`tsconfig.json`、`eslint.config.js`、`vitest.config.ts`、`compose.yaml`、`.nvmrc`、`src/`、`tests/`、`ui/`、`migrations/` ほか）と、CI の `.github/workflows/beer-game2.yml`（検証のみ） | この計画の承認で、作成してよいとします |
| 4 | **仮の既定値** | ブラウザセッション 24 時間、復帰資格 30 日、進行役の資格 30 日（暫定）、数量の上限 1000、最終週の上限 50。B4・B6 で、運営者と合意して確定する | 暫定の値で進めます |
| 5 | **v1 のコードの扱い** | `apps/beer-game-ai-dlc-classic` は参照のみ（変更しない）。`simulateWeek` などは、v1 を**参考にして、テストを先に書いて、新しく実装する**（コピーしない） | この方針で進めます |

---

## ステップ計画

各ステップは、**TDD（Red → Green → Refactor）**で進めます。ステップの終わりが承認ゲートで、**人が、テストとコードを全行理解して**承認してから、次へ進みます。テスト名には、ストーリー・受入条件の ID を含めます（例: `[US2.3/AC2.3.2] ...`）。

凡例: 🔵 設計・準備　🔴 Red（失敗するテスト）　🟢 Green（最小の実装）　🟡 Refactor　✅ 検証

### Step 1: リポジトリの土台（🔵）

- [x] 1.1 `.nvmrc`（26）、`package.json`（`engines`、スクリプト、依存関係は固定の版）、`tsconfig.json`（TypeScript 6.0、strict）
- [x] 1.2 `eslint.config.js`: **層の依存の検査**（`no-restricted-imports`: `domain` は他の層を import しない、`application` は `adapters` を import しない など）、警告 0
- [x] 1.3 `vitest.config.ts`: カバレッジのゲート（行・関数・文 85%、分岐 75%）、`adapters/http` を計測対象に含める
- [x] 1.4 `compose.yaml`（`postgres:18`）、`prettier` 設定、`.gitignore`
- [x] 1.5 ディレクトリ構成（`src/{domain,ports,application,adapters/{http,persistence},config}`、`tests/{unit,component,integration,e2e}`、`ui/`、`migrations/`）
- [x] 1.6 `.github/workflows/beer-game2.yml`（format、lint、typecheck、テスト、カバレッジ。PostgreSQL 18 のサービス）
- [x] 1.7 層の lint が、**違反を実際に検出する**ことの確認（意図的な違反で失敗し、戻して成功）

**ゲート 1**: 構成と lint のルールを、人が確認する。`npm run lint`、`typecheck`、`test` が空の状態で通る。

### Step 2: ドメイン — 値オブジェクトと週次計算（🔴🟢🟡）

- [x] 2.1 🔴 値オブジェクトのテスト: `Role`、`Quantity`（0〜1000）、`Week`（1〜50）、`Money`、`DemandSeries`、`DisplayName`、`Version`
- [x] 2.2 🟢 値オブジェクトの実装（生成時の検証）
- [x] 2.3 🔴 `simulateWeek` の **golden テスト**（既知の系列の期待値。JSD 改訂版キットの 12 ステップと 2 週遅延）と、**fast-check の性質**（決定論、非負、保存、費用、遅延、役割別の合計 = チームの合計）
- [x] 2.4 🟢 `simulateWeek` の実装。**役割別の週結果**（需要、出荷、発注、週末在庫、週末受注残、週次費用、累積費用）を返す
- [x] 2.5 🟡 Refactor（命名、重複の除去。ユビキタス言語に合わせる）

**ゲート 2**: golden の期待値が、教材（要件定義の BR-02〜BR-09）と一致することを、人が確認する。性質のテストの網羅を確認する。

### Step 3: ドメイン — Game 集約（🔴🟢🟡）

- [x] 3.1 🔴 `Game` のテスト: キット準拠の作成（`KitPreset`）、設定の検証（無効な需要系列は**対象週と修正内容**を返す）、参加（準備中のみ）、役割の割り当て（1 人 1 役割。**この Bolt では 1 役割 1 人**）、開始の条件（4 役割が割り当て済み）、不足している役割の通知
- [x] 3.2 🟢 `Game` の実装（**ルールは集約が持つ**）。ドメインイベントを返す
- [x] 3.3 🟡 Refactor

**ゲート 3**: ルールが集約に集まり、サービスに漏れていないことを確認する。

### Step 4: ドメイン — Session 集約（🔴🟢🟡）

- [x] 4.1 🔴 `Session` のテスト: 開始（設定の写し、初期状態）、意思決定の保存（進行中のみ、0〜上限、版）、週確定（4 役割が揃う、**要求された週と版が一致**、**役割別の週結果**、最終週で終了）、一回性（同じ冪等キーは同じ結果）、版の競合
- [x] 4.2 🟢 `Session` の実装（`simulateWeek` を呼ぶ）
- [x] 4.3 🟡 Refactor

**ゲート 4**: 週確定の不変条件（FR-09、BR-12）を、人が確認する。

### Step 5: ポートとユースケース（🔴🟢🟡）

- [x] 5.1 🔵 ポートの定義（`GameRepository`、`SessionRepository`、`Clock`、`IdGenerator`、`CredentialPolicy`）
- [x] 5.2 🔴 ユースケースのテスト（**メモリ上のポート**）: `CreateGame`、`JoinGame`、`AssignRole`、`StartGame`、`SaveDecision`、`CommitWeek`、問い合わせ（`Lobby`、`RoleState`）。冪等性、権限（進行役・参加者）
- [x] 5.3 🟢 ユースケースの実装（読み込み → 集約の呼び出し → 保存。**ルールを持たない**）
- [x] 5.4 🟡 Refactor

**ゲート 5**: アプリケーション層にルールが無いことを確認する（lint とレビュー）。

### Step 6: 永続化（PostgreSQL）（🔴🟢🟡）

- [x] 6.1 🔵 マイグレーション 001（`games`、`participants`、`browser_sessions`、`sessions`、`role_decisions`、`week_results`、`week_role_results`、`events`、`idempotency_records`。全表に `games` への `ON DELETE CASCADE` の外部キー）。`node-pg-migrate`
- [x] 6.2 🔴 DB 統合テスト（実 PostgreSQL 18。専用 DB 名の検査）: 版つきの更新（競合は行数 0）、冪等記録（暗号化した応答）、**確定の原子性（保存の途中の失敗を注入して、部分更新が残らない）**、`week_results` の主キーによる二重確定の防止、役割別の週結果の行
- [x] 6.3 🟢 リポジトリの実装（`SELECT … FOR UPDATE`、`WHERE version = $expected`、`pg_notify`）
- [x] 6.4 🟡 Refactor

**ゲート 6**: スキーマと、永続化の整合性（版、原子性）を、人が確認する。マイグレーションの内容は、**スキーマ変更のため、人が承認**する。

### Step 7: HTTP と観測性（🔴🟢🟡）

- [x] 7.1 🔴 API 統合テスト: ルート（games、participation、session、health）、Cookie（`HttpOnly`、`Secure`、`SameSite=Strict`）、Origin 検査、Problem JSON、`Idempotency-Key`、`If-Match`、相関 ID、**ログに資格・表示名・非公開値が含まれない**、**予期しないエラーが、相関 ID つきで記録される**、`/health` と **`/ready`（DB が使えないと失敗）**、他役割・他ゲームの拒否
- [x] 7.2 🟢 Fastify の実装（機能別のルート、zod 検証、Pino の構造化ログと `redact`、エラーハンドラー）
- [x] 7.3 🔴🟢 資格: 発行（256 ビット）、ダイジェスト + **鍵の版**、検証（定数時間）、**本番で鍵が未設定なら起動に失敗する**
- [x] 7.4 🔴🟢 SSE: 版の通知（`LISTEN/NOTIFY`）、再生なし。通知に状態の内容が無い
- [x] 7.5 🟡 Refactor

**ゲート 7**: ログの内容（秘匿）、エラーの記録、`/ready`、資格の検証を、人が確認する（セキュリティのため、密に検証する）。

### Step 8: UI（アウトサイドイン）（🔴🟢🟡）

- [x] 8.1 🔴 コンポーネントテスト（`ApiClient` を差し替え）: ルーティング（`/`、`/new`、`/join`、`/games/:id/lobby`、`/play`、`/console`）、権限が無ければ参加・復帰へ誘導、日本語の表示名の辞書、作成フォームの検証エラー（入力を保持）、ロビー、プレイ（役割別の状況、工場は「生産要請数」）、コンソール（入力状況、確定ダイアログ）
- [x] 8.2 🟢 UI の実装（Vite + React + react-router。機能単位 `features/`。`useLiveSnapshot`）。**最小の機能で動かす**（見た目の作り込みは後続）
- [x] 8.3 🟡 Refactor

**ゲート 8**: 画面の構造と、日本語の表示、フォーカス・題名の扱いを、人が確認する。

### Step 9: E2E（🔴🟢）

- [x] 9.1 🔴 Playwright: 進行役がゲームを作成 → 4 人が参加 → 役割を割り当て → 開始 → 4 役割が入力 → 進行役が確定 → 状態が更新される（`[US2.3/AC2.3.1]` ほか）
- [x] 9.2 🟢 通るまで、不足を埋める
- [x] 9.3 SSE を遮断しても、ポーリングで追いつくこと（`[US2.1]`）

**ゲート 9**: ローカルで、縦に通ることを、人が実際に操作して確認する。

### Step 10: 検証と終了（✅）

- [x] 10.1 `format:check`、`lint`、`typecheck`、全テスト、**カバレッジのゲート（85/85/85/75）**、すべて合格
- [x] 10.2 受入条件の対応表の生成（テスト名のストーリー ID から）
- [x] 10.3 `docs/` の更新（`apps/beer-game2` の README、運用手順書「アプリケーション開発環境セットアップ」の初版、`log.md`）
- [x] 10.4 **Bolt 終了報告**と、**判断と学び**（ジャーナル）。ゲート密度の見直し、以降の Bolt の所要の再調整
- [ ] 10.5 コミット（Step ごとに、意味のある単位で）

**ゲート 10（Bolt の承認）**: 人が、完了条件を確認し、Bolt を承認する。

---

## 完了条件（Definition of Done）

- [x] 対象の受入条件（上記）が、テストでパスしている（テスト名にストーリー ID を含む）
- [x] ローカルで、作成から確定までの E2E が通る
- [x] カバレッジのゲート（行・関数・文 85%、分岐 75%）を満たし、`adapters/http` が計測対象に含まれる
- [x] `lint`（層の依存を含む）、`typecheck`、`format:check` が警告 0 で通る
- [x] DB 統合テストが、CI で**必ず実行される**（スキップされない）
- [x] ログに、資格・表示名・非公開値が含まれない（テストで確認）。予期しないエラーが記録される
- [x] 本番相当の設定で、鍵が無ければ起動に失敗する（テストで確認）
- [ ] コードを、人が全行理解して承認した

### デモ項目

1. ローカルで、1 ゲーム（4 役割、数週）を、ブラウザで通す。
2. 進行役が、再読み込みしても、コンソールへ戻れる**ことは B4**。この Bolt では、ロビーと各画面の URL を直接開いたとき、権限が無ければ参加・復帰へ誘導されることを示す。
3. ログ（構造化 JSON）と、`/ready`（DB を止めると失敗する）を示す。

---

## リスクと対策

| リスク | 影響 | 対策 |
| :--- | :---: | :--- |
| 集約の粒度（`Game` と `Session`）が誤っている | 高 | Step 3〜6 で早期に検証し、誤りが分かればゲートで止めて設計を見直す |
| Node 26 / TS 6 / Vitest 5 / ESLint 10 の組み合わせの不具合 | 中 | Step 1 で、空の状態から確認する。問題があれば、版を一段下げる判断（Node 24、PG 17）を、人が行う |
| AI が層の規則を破る、ルールをユースケースに書く | 中 | lint とゲート。Step 5 で重点的に確認 |
| 計算の期待値が、教材とずれる | 高 | golden の期待値を、要件定義（BR）と照合してから実装する（ゲート 2） |
| 所要が 2 日を超える | 低 | UI（Step 8）を最小にする。超過は、B1 の実績としてリリース計画を再調整する |

## 完了後の流れ

- Bolt 終了報告（`bolt_1_report.md`）、判断と学びを、ジャーナル（`docs/journal/beer-game-ts/`）へ。
- B2（CI/CD とステージング）の計画を作成し、承認を得る。

## 更新履歴

| 日付 | 更新内容 | 更新者 |
| :--- | :--- | :--- |
| 2026-11-09 | 初版作成（AI が提案。人の承認待ち） | claude-code |
| 2026-11-10 | 承認（着手前の 5 項目）。実装の完了に合わせてチェックを更新 | claude-code |
