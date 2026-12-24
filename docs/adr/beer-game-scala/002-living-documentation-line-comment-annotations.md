---
type: ADR
title: "ADR-002: 用語集・イベント一覧・案内を、行コメントの注釈とソースの走査から生成する"
description: "ADR-001 が「未決」とした、Kotlin 版 ADR-018 の Scala での実現。行コメントの注釈（// @term・@event・@core・@tour・@landmark）を、domain のテストが走査して 8 本の文書を生成し、コミット済みの文書との差と設計書との不一致を CI で落とす。"
tags: [adr]
status: draft
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-12-24T08:55:00Z }
---

# ADR-002: 用語集・イベント一覧・案内を、行コメントの注釈とソースの走査から生成する

[ADR-001](./001-scala-version-of-beer-game-kotlin.md) は、beer-game-kotlin の ADR-018（型の注釈から用語集・イベント一覧を生成する）を「置き換える」とし、方針（型から生成し、不一致を CI で落とす）と 4 つの検査は引き継ぎ、実現は「Scala で設計時に定める（未決）」とした。この ADR は、その実現を定める。

日付: 2026-12-24

## ステータス

提案中（承認待ち）。2026-12-24 に、ユーザーが範囲（Kotlin 版と同じ 8 本）と方式（コメントの注釈の走査）を選んだ。承認は、承認待ちの判断 9（[設計書 index](../../design/beer-game-scala/index.md)）で行う。実装は、Living Documentation の適用として先に作った（`domain/src/test/scala/bgs/domain/` の `LivingDocs*.scala`・`AnnotationScanner.scala`）。

## コンテキスト

- 開発戦略は「手作業で更新する一覧は作らない。重複する知識は、不一致を検出するテストで守る」とする。Kotlin 版は型の注釈（`@Term`・`@EventSpec`・`@CoreConcept`・`@KeyLandmark`・`@GuidedTour`）から 8 本、Rust 版は doc コメントの注釈から 6 本の文書を生成している。
- Scala 版には、実行時に残る注釈が無い。Scala 3 の `StaticAnnotation` は実行時に残らず、Java の `RUNTIME` 注釈を使うには Java ソースの混在が要る。
- Scala 版の設計書は、イベントの一覧（EV-G\*・EV-S\*）の表を持つが、コードとの一致を確かめる仕組みが無かった。実際に突き合わせると、名前の差（EV-G06・EV-S09）と、まだ実装の無いイベント（EV-G10・G12・S06・S07）があった。
- Scala 版は、投影の表を持たず、読み取りはイベントの再生で状態を作る。Kotlin 版の「購読する投影」の列と、投影を走査する仕組みは要らない。

## 決定

- **注釈**: 行コメント 1 行（`// @種別 先頭 | 項目 | 項目`）。直後の宣言（scaladoc・別の注釈・`@` 付きの行を挟んでもよい）に結び付く。同じ宣言に複数付けてよい。種別は 5 つ。

  | 注釈 | 形 | 生成物 |
  | :--- | :--- | :--- |
  | `@event` | `ID \| 発生する条件 [\| 設計書での名前]` | イベント一覧 |
  | `@term` | `用語 \| 定義 \| 出典` | 用語集 |
  | `@core` | `コンテキスト \| なぜ核心か` | コアのハイライト |
  | `@tour` | `ツアー 順位 区分 \| 説明` | ガイドツアー 3 本 |
  | `@landmark` | `地図 区分 \| 説明` | サイトシーイング・マップ 2 本 |

- **scaladoc ではなく行コメント**: 既存の宣言の多くは scaladoc を持つ。注釈を `/** */` に混ぜると、1 つの宣言に 2 つの文書コメントが付くか、既存の説明を書き換えることになる。行コメントなら、既存の説明に触れず、Scalafmt の折り返しも受けず、scaladoc の出力に注釈が混ざらない。注釈を追加しても、コードの意味は変わらない。
- **生成**: `domain` のテストの中（標準ライブラリと munit だけ。**依存を足さない**）。`apps/beer-game-scala/{domain,application,adapter-persistence,adapter-http,app}/src/main/scala` を走査する。イベントの項目は `enum GameEvent`・`enum SessionEvent` の宣言から、層の依存の向きは `build.sbt` の `dependsOn`（テストだけの依存を除く）から、API の経路は `apps/beer-game-contracts/openapi.yaml` から導く。
- **出力**: `docs/design/beer-game-scala/generated/` に 8 本（`glossary.md`・`events.md`・`core-highlight.md`・`architecture-sightseeing-map.md`・`ddd-sightseeing-map.md`・`cqrs-tour.md`・`event-sourcing-tour.md`・`walking-skeleton-tour.md`）。フロントマター以外を、手で編集しない。再生成は `just livingdoc`（`sbt -Dbgs.docs.update=true "domain/testOnly bgs.domain.LivingDocsSpec"`）。`build.sbt` の `domain` に、sbt のシステムプロパティを fork したテストへ渡す設定を足した。
- **検査（`sbt test` に含まれ、CI の `check` ジョブで走る）**:
  1. 生成物が、コミット済みの文書と一致する（差があれば `just livingdoc` を促す）。
  2. `enum GameEvent`・`enum SessionEvent` の全 case に `@event` がある。ID の形（`EV-G` / `EV-S` と 2 桁）・重複を調べる。`@event` が case 以外に付いていたら失敗にする。
  3. イベントの ID と名前が、設計書（`domain-model.md`）の表と一致する。意図した差は、注釈の 3 番目の項目に設計書での名前を書いて明示する（EV-G06・EV-S09 の 2 件）。設計書にあって未実装のイベントは、一覧に別に載せる。
  4. `@core` は、設計書（Kotlin 版）の「中核」のコンテキストだけで、10 個以内。中核のコンテキストにそれぞれ付く。`@landmark` は地図ごとに 5〜10 個で、区分は定義の中にある。ツアーは 10 ステップ以内で、順位が一意。未知の注釈と、宣言の無い注釈は失敗にする。
- **付ける範囲**: 案内に要る少数だけ（既存コードへの一括適用はしない）。

## 影響

### ポジティブ

- イベントの ID・名前・ストリーム・項目が、コードから生成され、設計書の表との不一致が CI で落ちる。導入の時点で、EV-G06・EV-S09 の名前の差と、未実装の 4 件を可視化できた。
- 新しく参加する人の入口（コアのハイライト、ツアー 3 本、マップ 2 本、用語集）が、改名や移動に追従する。
- 新しい依存が無く、WartRemover・Scalafix・`-Werror` の対象は、テストのコードだけが増える（本番のコードは、コメントが増えるだけ）。

### ネガティブ・リスク

- **走査は書き方に依存する**: 宣言の読み取りは正規表現（modifier・`def`・`class`・`object`・`trait`・`enum`・`type`・`val`・`case`）と、インデントによる囲む型の判定による。書き方が変わると、検査が失敗して気づける（黙って欠けない）。
- 注釈は行コメントなので、コンパイラも IDE も検査しない。タグの綴りの誤りは、走査器が「未知の注釈」として失敗にする。
- 「発生する条件」「なぜ核心か」は注釈の手書きで、実装との一致は検査しない。
- 「中核」のコンテキストの表は Kotlin 版の設計書が正本で、Scala 版は読み取るだけ。Kotlin 版の表が変わると、Scala 版の検査が失敗する。
- 設計書だけの変更では、CI のパスフィルター（`apps/beer-game-scala/**`）に当たらず、突き合わせが走らない（`docs/design/beer-game-scala/domain-model.md` を変えたときなど）。パスフィルターの変更は人の判断とし、ここでは変えていない。
- 設計書の EV-S09 は `RoleHolderReplaced`、コードは `AssignmentsReplaced` で、名前が違う。設計書は「設計書の表の名前を採る」としているため、コードを合わせる（永続化済みのイベントの種別の変更はアップキャストを要する）か、設計書を直すかは、別の判断として残る。

## 代替案

| 案 | 内容 | 採らない理由 |
| :--- | :--- | :--- |
| B: scaladoc の注釈（`/** @term … */`） | 既存の文書コメントに書く | 既存の説明と混ざる。1 つの宣言に 2 つの文書コメントを付けるか、既存の説明を書き換える必要がある。折り返しの設定にも依存する |
| C: `StaticAnnotation` | Scala の注釈クラスを domain に足す | 実行時に残らないので、結局ソースの走査になる。注釈クラスと、WartRemover・Scalafix との相性の確認が増える |
| D: Java の `RUNTIME` 注釈とリフレクション | Kotlin 版と同じ方式で型を読む | Java ソースの混在が要る。Scala 3 の `enum` や `opaque type` からは読みにくい |
| E: scalameta で構文木を読む | 走査を正確にする | 依存が増える（新しい依存は導入時に承認を得る）。現在の規模では、行の走査で足りる |
| F: 手書きのまま | 設計書の表だけを正本にする | すでに名前の差があった。手作業の一覧は更新されなくなる |

## 未確認

- 用語の網羅（注釈を付けた項目は少数。新しく足す概念から付ける）。
- 設計書だけを変えたときにも、突き合わせが走る CI のパスフィルター。
- ID の形（`EV-S07`・`EV-S06` など）の扱い。設計書にあって未実装の 4 件は、実装の時に注釈を足す。
- Scala 版の `README` を持たないため、コードの案内の入口は、設計書 index の「生きたドキュメント」の節にある。

## 参照

- [ADR-001](./001-scala-version-of-beer-game-kotlin.md)、[beer-game-kotlin の ADR-018](../beer-game-kotlin/018-living-documentation-annotations.md)、[beer-game-rust の ADR-002](../beer-game-rust/002-living-documentation-doc-comments.md)
- [生成物](../../design/beer-game-scala/generated/events.md)、[Living Documentation 導入ガイド](../../reference/LivingDocumentation導入ガイド.md)
