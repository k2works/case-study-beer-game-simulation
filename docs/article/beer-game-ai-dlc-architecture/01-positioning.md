---
type: Article
title: "第 1 章 2 つの実装の位置づけ"
description: "apps/beer-game-ai-dlc-classic と apps/beer-game-ai-dlc-v2 の系譜、作り直した理由、引き継いだものを、実物の数値で整理する。"
tags: [article, architecture]
status: stable
generated: { by: claude-code, at: 2026-12-24T11:00:00Z }
---

# 第 1 章 2 つの実装の位置づけ

この記事は、同じ題材（ビールゲームのシミュレーション）を AI-DLC で 2 回作った結果を、アーキテクチャの面から比べます。比べるのは次の 2 つです。

- `apps/beer-game-ai-dlc-classic`（旧 `apps/beer-game`。以降 classic）
- `apps/beer-game-ai-dlc-v2`（旧 `apps/beer-game3`。以降 ai-dlc-v2）

本章では、2 つがどういう関係にあるか、なぜ作り直したか、何を引き継いで何を捨てたかを押さえます。以降の章（構成、集約、永続化、検証、設計判断）の前提になります。

## 1.1 名前の注意

ディレクトリ名の変更（commit `077d1166`）の前後で、同じ実装が別の名前で呼ばれています。混乱しやすいので、先に対応を示します。

| 現在のディレクトリ | 旧名 | 設計書での呼び名 | 本記事での呼び名 |
| :--- | :--- | :--- | :--- |
| `apps/beer-game-ai-dlc-classic` | `apps/beer-game` | v1 | classic |
| `apps/beer-game-ts` | `apps/beer-game2` | v2 | beer-game-ts（比較の対象外。7 章のレーダーチャートでだけ、参考として加える） |
| `apps/beer-game-ai-dlc-v2` | `apps/beer-game3` | （設計書なし） | ai-dlc-v2 |

設計書（`docs/design/beer-game-ts`、`docs/adr/beer-game-ts`）で「v2」と書かれているのは `apps/beer-game-ts` のことで、`apps/beer-game-ai-dlc-v2` ではありません。ai-dlc-v2 の設計書は `docs/design/` に存在せず、設計の成果物は AI-DLC の記録（第 6 章）にあります。

名前が変わっていない箇所も残っています。たとえば次のとおりです（確認したもの）。

- `apps/beer-game-ai-dlc-v2/package.json` の `name` は `beer-game3` のまま。`apps/beer-game-ai-dlc-classic/package.json` は `@beer-game/app`。
- CI のワークフローは、classic が `.github/workflows/beer-game-u1.yml`、ai-dlc-v2 が `.github/workflows/beer-game3.yml`。ワークフローの中の作業ディレクトリは変更後の `apps/beer-game-ai-dlc-*` を指しています。
- ai-dlc-v2 の `aidlc/` ディレクトリには、セッションの束縛ファイル 1 つ（`.aidlc-sessions/*.binding.json`）しかありません。AI-DLC の成果物の実体はリポジトリ直下の `aidlc/spaces/default/intents/` にあります。

## 1.2 系譜

3 つの実装の関係を、コミットと記録から確かめました。

```mermaid
flowchart LR
  classic["classic<br/>apps/beer-game-ai-dlc-classic<br/>旧 beer-game<br/>初回コミット 2026-10-28"]
  ts["beer-game-ts<br/>旧 beer-game2、設計書の v2<br/>土台コミット 2026-11-10"]
  v2["ai-dlc-v2<br/>apps/beer-game-ai-dlc-v2<br/>旧 beer-game3<br/>初回コミット 2026-11-12"]
  classic -->|"ADR-001: 差分を解消して作り直す"| ts
  classic -->|"v1 の要件定義を出発点に 1 から作る"| v2
  ts -.->|"設計の参考のみ。コードは複製しない"| v2
```

依頼文には「classic から beer-game-ts を経て ai-dlc-v2 へ」という直線の系譜が書かれていました。実物を読むと、これは少し違います。

- beer-game-ts は、classic の実装と要件の差分を解消するために作られました（`docs/adr/beer-game-ts/001-rebuild-as-beer-game2.md`）。コンテキストに、classic で見つかった不足が列挙されています。
- ai-dlc-v2 の Inception では、元の要求を `docs/requirements/beer-game/requirements_definition.md`（classic の要件）としています。依頼文は「`docs/requirements/beer-game/requirements_definition.md` をもとに beer-game3 開発プロジェクトを 1 から立てる」でした。範囲は「v1 の要件だけ。v2 で増えた共同入力、観察者の拡張、自動確定などは含めない」と書かれています（`aidlc/spaces/default/intents/261111-beer-game3-setup/inception/requirements-analysis/requirements.md`）。
- beer-game-ts の扱いは「設計の参考にとどめる」です（同じ要件定義書の出典欄と、`aidlc/.../units-generation/unit-of-work.md` の U1 の実装メモ「土台コードなしで 1 から作る。beer-game2 のコードは複製しない」）。

つまり ai-dlc-v2 は、classic の要件から出発した「もう 1 本の作り直し」で、beer-game-ts の設計判断は参照されるものの、直系の後継ではありません。この記事が classic と ai-dlc-v2 を直接比べるのは、同じ要件（v1）に対する 2 通りの解を並べられるからです。beer-game-ts は、判断の変化を読む手がかりとして、必要な箇所だけ参照します。

## 1.3 なぜ作り直したのか

### classic から beer-game-ts へ

beer-game-ts の ADR-001 は、classic の問題を次のように挙げています（抜粋して要約）。

- 学習の目的に関わる不足: 振り返りと出力が全役割の合計だけ。
- 運用の前提の不足: ログとメトリクスがない。`/health` がデータベースを確認しない。デプロイが未実装。
- セキュリティの不足: 資格のダイジェスト用の鍵が、本番で固定の開発用の値。
- 設計の偏り: ルールが `GameService` に集中し、ドメインは週次計算しか持たない。

これらは本記事の後半で、コードを見て確かめます（classic のドメインが 2 ファイル 161 行であることは第 2 章、振り返りが合計だけであることは第 4 章）。

### classic から ai-dlc-v2 へ

ai-dlc-v2 の作り直しの動機は、設計書ではなく AI-DLC の記録にあります。確認できた事実は次の 3 つです。

1. classic を作った intent（`aidlc/spaces/default/intents/261027-beer-game-development`）の Domain Design は、`GameSession` が進行を所有し、純粋な `SimulationEngine` が計算する構成と、既知系列の golden test を決めていました（`inception/domain-design/decisions.md` の ADR-001）。ところが classic の実装には、この名前も golden test もありません（`grep -rln "GameSession\|SimulationEngine" apps/beer-game-ai-dlc-classic/src apps/beer-game-ai-dlc-classic/tests` は何も返さず、`golden` を含む試験もありません）。classic の実装は `GameService` と関数 `simulateWeek` で、設計の名前が実装に届いていません。
2. ai-dlc-v2 の Domain Design の ADR-006 は、その決定を「前回の決定の引き継ぎ」として明記し、今度は `GameSession`・`SimulationEngine` として実装しました（第 3 章）。
3. team の方針（`team.md`）は、最初に「1 ゲーム、4 役割、1 週を確定して状態を表示する」薄い一通りを作ることを定めています。classic も U1 をウォーキングスケルトンとして作っており（commit `5355ed4e`「walking skeleton を実装」）、ここは引き継がれています。

作り直しの動機を 1 つに絞れる記述は見つかりませんでした。また classic の ADR は「実装済みの決定を事後に記録したもの」（`docs/adr/beer-game/002` のステータス欄）で、作る前に判断した記録ではありません。この違いは第 6 章で扱います。

### 設計の記録と実装を並べて読む

1.3 の 1 と 2 を、実物で確かめます。

#### classic の設計の記録と、classic の実装

`aidlc/spaces/default/intents/261027-beer-game-development/inception/domain-design/decisions.md`（3〜11 行）

```markdown
## ADR-001: 週次計算を pure SimulationEngine に分離する

### Context

週確定は永続化、冪等性、認可を伴う一方、在庫・受注残・遅延・費用計算は同じ入力から同じ結果を返す必要があります。walking skeleton では UI、application、計算、永続化を接続しつつ、計算規則を golden test で保護します。

### Decision

GameSession が transaction と進行状態を所有し、状態と 4 役割の意思決定を pure な SimulationEngine へ渡します。SimulationEngine は外部依存を持ちません。
```

`apps/beer-game-ai-dlc-classic/src/application/game-service.ts`（475〜476 行）

```typescript
      const transition = simulateWeek(game.session, decisions, DEFAULT_SETTINGS);
      game.session = transition.snapshot;
```

読みどころ

- 設計は「`GameSession` が進行を所有し、`SimulationEngine` へ渡す」と書きます。実装は `GameService` が `simulateWeek` を呼びます。名前と責務の割り当てが、設計の記録と一致していません。
- 設計は「計算規則を golden test で保護する」と書きますが、classic の `tests/` に golden test はありません（`grep -rli golden apps/beer-game-ai-dlc-classic/tests` は何も返しません）。
- 「純粋な計算を分ける」という核は実装にも届いています（第 3 章 3.5）。届かなかったのは、名前・責務の線・golden test です。

#### ai-dlc-v2 の設計の記録

`aidlc/spaces/default/intents/261111-beer-game3-setup/inception/domain-design/decisions.md`（71〜74 行）

```markdown
## ADR-006: 週次計算を副作用のない部品に分離する（前回の決定の引き継ぎ）

- **Context**: 前回の作業（beer-game-development）で、「週次進行と永続状態は GameSession が所有し、副作用のない決定論的計算を SimulationEngine に分離した」と決めた。NFR1（同じ入力から常に同じ結果）と、team の方針（既知系列の golden test）が、この分離を支える。
- **Decision**: SimulationEngine は、時計、乱数、保存、通信に触れない。入力（現在の状態、受注、意思決定、設定）から、次の状態、出荷、費用を返す。
```

読みどころ

- 「前回の決定の引き継ぎ」と明記し、前回の intent の用語（`GameSession`、`SimulationEngine`）をそのまま使います。決定の系譜が文書から辿れます。
- 決定の支えとして、NFR1 と team の方針（golden test）が引かれます。この方針は、第 5 章で `tests/u2/features/golden-50-weeks.spec.ts` として実体を確認します。

## 1.4 引き継いだもの、変えたもの

実物から確認できる範囲で整理します。

| 項目 | classic | ai-dlc-v2 | 引き継ぎ |
| :--- | :--- | :--- | :--- |
| 言語・実行環境 | TypeScript、Node.js（CI は 22） | TypeScript、Node.js 26 | 言語は同じ。版は更新 |
| Web フレームワーク | Fastify 5 | Fastify 5 | 同じ |
| 画面 | React 19、Vite | React 19、Vite | 同じ |
| データベース | PostgreSQL（CI は 16） | PostgreSQL 18 | 同じ。版は更新 |
| 入力検証 | zod 4 | zod 4 | 同じ |
| 週次計算 | 純粋関数 `simulateWeek` | 純粋関数 `computeWeek`（`SimulationEngine`） | 判断を引き継ぎ（ADR-006）、実装は別 |
| 役割名 | `FACTORY`、`DISTRIBUTOR`、`WHOLESALER`、`RETAILER` | `factory`、`wholesaler1`、`wholesaler2`、`retailer` | 変更（一次卸・二次卸の呼び名） |
| 集約の置き場 | `application/game-service.ts` の `Game` | `session/game-session.ts` の `GameSession` | 変更（第 3 章） |
| 読み取りの作り方 | イベントから投影を再構築 | 保存済みの行から呼び出した人ごとの投影 | 変更（第 4 章） |
| 週の確定通知 | SSE で版を通知 | 画面が 1 秒間隔でポーリング（既定 `pollMs = 1000`） | 変更（第 4 章） |
| 保持期間後の削除 | SQS と所有者別ワーカーの Saga | 外部キーの `on delete cascade` と定期処理 | 変更（第 4 章） |
| 層の依存の検査 | なし | lint の `no-restricted-imports` と構造の試験 | 追加（第 5 章） |

第 3 章以降で、これらの「変更」のそれぞれについて、コードと根拠を示します。

## 1.5 規模の比較

規模は、次のコマンドで両方を同じ条件で数えました（リポジトリ直下から実行、commit `565b75ac` 時点）。

```bash
cd apps/<対象>
find src -type f | wc -l                  # src のファイル数
find src -type f | xargs cat | wc -l      # src の行数
find tests -type f \( -name '*.test.ts' -o -name '*.test.tsx' -o -name '*.spec.ts' -o -name '*.spec.tsx' \) | wc -l
find tests -type f \( -name '*.test.ts' -o -name '*.test.tsx' -o -name '*.spec.ts' -o -name '*.spec.tsx' \) | xargs grep -hE "^\s*(it|test)(\.each|\.skip|\.only)?\(" | wc -l
```

| 指標 | classic | ai-dlc-v2 |
| :--- | ---: | ---: |
| `src` のファイル数（画面を含む） | 25 | 54 |
| `src` の行数（画面を含む） | 5,061 | 10,131 |
| うち画面（`src/ui`、`src/web`）のファイル数 / 行数 | 11 / 1,860 | 19 / 3,204 |
| うちサーバー側のファイル数 / 行数 | 14 / 3,201 | 35 / 6,927 |
| `tests/` の試験ファイル数 | 27 | 84 |
| `tests/` の試験定義（`it(`・`test(` で始まる行）の数 | 189 | 838 |
| マイグレーションのファイル数 / 行数 | 5 / 174 | 5 / 283 |
| テーブル数（`create table` の数） | 24 | 12 |

読むときの注意が 3 つあります。

- 試験定義の数は、`it.each` を 1 件と数えるため、実行時の件数より少なくなります。ai-dlc-v2 の AI-DLC の記録（`construction/build-and-test/test-results.md`、2026-11-14 の実行）には「84 ファイル、959 件が通過、失敗 0、スキップ 0」とあります。classic 側は、依存パッケージを導入していない手元では実行できなかったため、実行時の件数は確認していません。
- classic の `tests/` には Playwright の E2E 3 ファイル（6 件）が含まれます。ai-dlc-v2 の E2E は `tests/` の外の `verification/e2e` にあり（5 ファイル、8 件）、上の表には入っていません。
- classic のテーブル数が多い（24）のは、保持期間の Saga（`deletion_sagas` など 8 表）と学習用の投影・カーソル（5 表）を持つためです。この差は第 4 章で扱います。

行数だけを見ると ai-dlc-v2 は classic の約 2 倍ですが、これは機能が多いからとは限りません。classic に無いもの（役割別の権限表、履歴、結果と CSV・JSON の出力、参加の試行の窓、負荷と画面の検証基盤）が加わっている一方、classic にあって ai-dlc-v2 に無いもの（SQS の Saga、SSE、outbox の配信）もあります。機能の範囲が同じでないため、行数で優劣は言えません。

## 1.6 この記事の読み方

- 第 2 章は、ディレクトリと依存の向きを比べます。
- 第 3 章は、ゲームと進行を誰が持つか、週の計算をどう分けたかを比べます。
- 第 4 章は、保存と読み取り（outbox と投影、役割別の投影）を比べます。
- 第 5 章は、CI、BDD、golden test、境界の検査を比べます。
- 第 6 章は、ADR と AI-DLC の成果物を、設計の変化の根拠として読みます。

比べられない項目は、その理由を書きます。たとえば classic には ai-dlc-v2 の `tests/u6` に当たる負荷の合否判定がないため、第 5 章では「比較できない」と明記します。
