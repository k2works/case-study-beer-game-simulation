---
type: Plan
title: "記事 A: 4 言語で読む Living Documentation — 執筆計画"
description: "beer-game-kotlin の generated/ を基準に、Rust・Scala・TypeScript の同名の生成物を比べ、最後にレーダーチャートで言語の特性を統合解説する記事の計画。"
tags: [article, living-documentation]
status: draft
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-12-24T10:30:00Z }
---

# 記事 A: 4 言語で読む Living Documentation — 執筆計画

## 位置づけ

- **読者**: 同じ設計を別の言語で再現しようとする開発者。コードから案内を生成する仕組みを、自分の言語に持ち込みたい人。
- **基準**: `docs/design/beer-game-kotlin/generated/`。他の 3 言語は、同名の文書との差を解説する。
- **題材**: 各言語の `generated/` の 8 本（用語集、イベント一覧、コアのハイライト、マップ 2 本、ツアー 3 本）。
- **範囲外**: アプリケーション全体の作り方。生成の仕組みと、生成物が語る設計に絞る。

## 対象の一覧

| 言語 | アプリ | 生成物 | 注釈の方式 | 方式の記録 |
| :--- | :--- | :--- | :--- | :--- |
| Kotlin（基準） | `apps/beer-game-kotlin` | `docs/design/beer-game-kotlin/generated/` | アノテーション（注釈はソースの文字列から読む） | ADR-018 |
| Rust | `apps/beer-game-rust` | `docs/design/beer-game-rust/generated/` | doc コメント `/// @…` | ADR-002 |
| Scala | `apps/beer-game-scala` | `docs/design/beer-game-scala/generated/` | 行コメント `// @…` | ADR-002（承認待ち） |
| TypeScript | `apps/beer-game-ts` | `docs/design/beer-game-ts/generated/` | JSDoc タグ `@…` | 設計書 index |

## 章構成

| 章 | 題 | 焦点 | 根拠にする生成物 |
| :--- | :--- | :--- | :--- |
| 1 | なぜコードから案内を生成するか | 8 本の役割と読む順番 | Kotlin の `core-highlight`、`walking-skeleton-tour` |
| 2 | 注釈の方式 | 4 つの方式と、走査の書き方への依存 | 各言語の ADR、走査器 |
| 3 | イベントと用語 | イベント一覧の比較。Scala の未実装 4 件と名前の差 2 件。TS の監査にとどまる事実 | `events.md`、`glossary.md` |
| 4 | アーキテクチャ | 層の依存の向きを、ビルド定義（Gradle・Cargo・sbt）と import から導く方法 | 2 本のマップ |
| 5 | CQRS とイベントソーシング | 事実が状態の正本か。読み取りは投影・再生・週結果の行のどれか | 2 本のツアー |
| 6 | ウォーキングスケルトン | 同じ縦の流れを 4 言語で並べる | `walking-skeleton-tour.md` |
| 7 | 統合解説 | 言語の特性をレーダーチャートで比較する | 1〜6 章の事実 |

## 7 章のレーダーチャートの方針

mermaid の `radar-beta` で描く。軸と、点の根拠を先に決める。**点は著者の判断**で、根拠の列を表で示し、主観は主観と書く。

| 軸（案） | 根拠にする事実 |
| :--- | :--- |
| 型での不変条件の表現 | 値オブジェクトとスマートコンストラクタの有無 |
| 注釈の取り出しやすさ | 方式と、走査の正規表現への依存 |
| 核の純粋さ | 副作用を持たない関数の割合と、その強制手段 |
| イベントソーシングの徹底度 | 事実が状態の正本か、監査にとどまるか |
| 静的検査の厳しさ | `-Werror`・clippy・WartRemover・ESLint の設定 |
| 生成器の実装コスト | 生成器の行数と、依存の数 |

## 執筆のルール

- 引用するコードと数値は、実物から転記する。数は、記事に載せる前にコマンドで数え直す。
- 表の行・列と、言語の件数の表記は、追加のたびに全箇所を更新する。
- 実在しない事実を書かない。比較できない項目は、「無い」と理由を書く。

## 前提の確認（着手前）

- [ ] mkdocs の mermaid（11.17.2）で `radar-beta` が描けるか（実描画は未確認）
- [x] 各言語の生成物が、最新のコードと一致しているか（PR #11 の CI で確認）
- [x] 4 言語の件数（イベント、用語、見どころ）を数え直した

## 進捗

| 章 | 状態 |
| :--- | :--- |
| 1〜7 | 執筆済み（草稿）。引用した数値は 2026-12-24 時点 |
