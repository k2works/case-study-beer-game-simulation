---
type: Article
title: "7. 統合解説 — 言語の特性をレーダーチャートで比べる"
description: "1〜6 章で確かめた事実から、4 言語の特性を 6 つの軸で採点し、レーダーチャートで比べる。点は著者の判断で、根拠を表で示す。"
tags: [article, living-documentation]
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-12-24T11:00:00Z }
---

# 7. 統合解説 — 言語の特性をレーダーチャートで比べる

1〜6 章で、4 言語の `generated/` を比べました。最後に、**言語の特性を 6 つの軸**にまとめ、レーダーチャートで並べます。

> **採点は著者の判断です。** 客観的な測定値ではありません。各点の根拠は、下の表に示します。根拠が弱い軸は、弱いと書きます。別の人が採点すれば、点は変わります。

## 6 つの軸

| 軸 | 見ているもの | 高い点の条件 |
| :--- | :--- | :--- |
| 注釈の構造化 | 注釈が、コンパイラや型に検査されるか | 書き間違いを、生成より前に見つけられる |
| 静的検査の厳しさ | ビルドと lint が、緩い書き方を拒むか | 警告をエラーにし、危険な書き方を禁じる |
| 層の依存の強制 | 内側が外側を参照できないことを、仕組みで保つか | 参照そのものが、ビルドで不可能になる |
| イベントソーシングの徹底度 | 事実が状態の正本か | 状態を、事実の畳み込みだけで取り戻す |
| 読み取りモデルの分離 | 読み取りが、書き込みと別のモデルか | 投影の表を持ち、作り直せる |
| 生成器の軽さ | 生成器の規模が小さいか | 行数が少なく、依存が無い |

## 点の根拠

点は 1〜5 です。

| 軸 | Kotlin | Rust | Scala | TypeScript | 根拠 |
| :--- | :---: | :---: | :---: | :---: | :--- |
| 注釈の構造化 | 5 | 3 | 2 | 3 | Kotlin はアノテーションで、引数の名前と型をコンパイラが見る。Rust は doc コメント、TypeScript は JSDoc で、ツールがコメントとして認識する。Scala は通常の行コメントで、最も構造が無い |
| 静的検査の厳しさ | 4 | 5 | 5 | 4 | Kotlin は `allWarningsAsErrors`、detekt、ktlint。Rust は `unsafe_code = "forbid"` と、clippy の `unwrap_used`・`expect_used`・`panic`・`indexing_slicing` などの deny。Scala は `-Werror` と 13 個の Wart。TypeScript は `strict` と `noUncheckedIndexedAccess` と ESLint |
| 層の依存の強制 | 5 | 5 | 5 | 3 | Kotlin・Rust・Scala はモジュール分割で、参照そのものができない。TypeScript は 1 パッケージで、ESLint の規則が破られると lint が失敗する |
| イベントソーシングの徹底度 | 5 | 5 | 4 | 2 | Kotlin・Rust は畳み込みで復元し、符号化・読み替え・作り直しまで持つ。Scala は再生で復元するが、投影と作り直しは持たない。TypeScript は監査の記録で、状態は集約の行から読む |
| 読み取りモデルの分離 | 5 | 5 | 3 | 3 | Kotlin・Rust は投影の表と作り直し。Scala は命令と問い合わせの経路は別だが、読み取りの形は再生に縛られる。TypeScript は週結果の行を別の読み取り口から SQL で読むが、投影ではない |
| 生成器の軽さ | 4 | 2 | 5 | 3 | 生成器の行数（下表）が少ないほど高い。Rust は標準ライブラリだけに依存する（ADR-002）。他の 3 言語の依存は、数えていない |

### 静的検査の設定を読む

「静的検査の厳しさ」の点は、各言語の設定ファイルから読みました。

**Rust**（`Cargo.toml` のワークスペース lint）:

```toml
[workspace.lints.rust]
unsafe_code = "forbid"
unused_must_use = "deny"

[workspace.lints.clippy]
unwrap_used = "deny"
expect_used = "deny"
panic = "deny"
todo = "deny"
indexing_slicing = "deny"
wildcard_enum_match_arm = "deny"
match_wildcard_for_single_variants = "deny"
print_stdout = "deny"
print_stderr = "deny"
dbg_macro = "deny"
let_underscore_must_use = "deny"
```

**Scala**（`build.sbt`）:

```scala
// ガイド（関数型プログラミングガイド_Scala編 §9.4）の 13 個の Wart
val strictWarts = Seq(
  Wart.Var,
  Wart.Null,
  Wart.Throw,
  Wart.OptionPartial,
  Wart.TryPartial,
  Wart.EitherProjectionPartial,
  Wart.IterableOps,
  Wart.AsInstanceOf,
  Wart.IsInstanceOf,
  Wart.Return,
  Wart.MutableDataStructures,
  Wart.TripleQuestionMark,
  Wart.DefaultArguments
)

scalacOptions ++= Seq(
  "-deprecation",
  "-feature",
  "-Werror",
  "-Wunused:all",
  "-Wvalue-discard",
  "-Wnonunit-statement"
),
```

**Kotlin**（ルートの `build.gradle.kts`）:

```kotlin
extensions.configure<KotlinJvmProjectExtension> {
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

extensions.configure<DetektExtension> {
    buildUponDefaultConfig = true
    allRules = false
```

**TypeScript**（`tsconfig.json`）:

```json
"strict": true,
"noUncheckedIndexedAccess": true,
```

読みどころ:

- Rust の `unwrap_used`・`expect_used`・`panic`・`indexing_slicing` は、**実行時に落ちうる書き方そのもの**を禁じます。2 章の走査器が `Result` と `?` で書かれているのは、この規則の結果です。
- Scala の Wart は、`Var`・`Null`・`Throw`・`OptionPartial`（`.get`）など、**部分関数と可変**を禁じます。2 章の Scala の走査器には `var` と `sys.error` がありますが、これは**試験側のコード**です。`build.sbt` が `Test / scalacOptions ~= (_.filterNot(_.startsWith("-P:wartremover")))` で、Wart を試験から外しているためです。Wart が守るのは本体のコードです。
- Kotlin は、警告を全部エラーにする `allWarningsAsErrors` と、detekt、ktlint の組み合わせです。Rust や Scala のような「禁止する書き方の一覧」は、この設定からは読み取れません。そこが、点が 1 つ低い理由です。
- TypeScript の `noUncheckedIndexedAccess` は、6 章の `s.incomingGoods[0] ?? 0` に効いています。

生成器の行数は、次のとおりです。

| 言語 | 行数 | 数えたファイル |
| :--- | ---: | :--- |
| Scala | 689 | `AnnotationScanner.scala`、`LivingDocs.scala` |
| Kotlin | 937 | `LivingDocumentation.kt`、`AnnotationScanner.kt`、`CoreHighlight.kt`、`GuidedTours.kt`、`SightseeingMaps.kt`、`MapDoc.kt`、`TourOperations.kt` |
| TypeScript | 1211 | `scripts/guided-tour.ts`、`scripts/living-docs.ts`、`scripts/lib/guided-tour.ts`、`scripts/lib/living-docs.ts` |
| Rust | 1442 | `crates/livingdoc/src/*.rs` |

この数え方には限界があります。**数えたファイルの範囲が、言語ごとに違います。** Rust は独立したクレートで、`main.rs`・`lib.rs` などの入口を含みます。Scala と Kotlin は試験の中に置いた生成器です。行数は、おおよその規模と読んでください。

## レーダーチャート

```mermaid
radar-beta
  title 4 言語の特性（著者の採点）
  axis a1["注釈の構造化"], a2["静的検査の厳しさ"], a3["層の依存の強制"], a4["ES の徹底度"], a5["読み取りの分離"], a6["生成器の軽さ"]
  curve kotlin["Kotlin"]{5, 4, 5, 5, 5, 4}
  curve rust["Rust"]{3, 5, 5, 5, 5, 2}
  curve scala["Scala"]{2, 5, 5, 4, 3, 5}
  curve ts["TypeScript"]{3, 4, 3, 2, 3, 3}
  max 5
  min 0
  ticks 5
  showLegend true
```

## 読み解く

### Kotlin: 偏りが少なく、形が揃っている

注釈の構造化と、イベントソーシングと読み取りの分離で最も高い点です。Kotlin がこのシリーズの基準になれたのは、**注釈の型検査と、投影の仕組みが、最初から揃っている**からです。

### Rust: 検査の厳しさと、設計の徹底

静的検査と層の強制、イベントソーシングは最高点です。一方、生成器が最も大きく、注釈もコメントの走査です。**言語が守りを固める一方で、周辺の道具は自前で書く**、という Rust らしい形が出ています。

### Scala: 軽く、厳しく、少しだけ手薄

生成器が最も小さく、Wart と `-Werror` で検査が厳しいです。注釈は通常の行コメントで、構造が最も弱い。読み取りの分離は再生に頼ります。**少ない仕組みで、必要な線は守る**選択です。ADR-002 は承認待ちなので、この方式は暫定です。

### TypeScript: 層と事実の扱いが、最も緩い

層の強制は ESLint だけで、事実は監査の記録にとどまります。これは**欠陥ではなく、選択**です。設計書が、そう位置づけています。得るのは、状態の読み書きの素直さです。手放すのは、事実から状態を取り戻す力です。

## 軸の限界

6 つの軸で、言語の優劣は決まりません。

- **言語の特性ではなく、実装の選択を測っている軸があります。** イベントソーシングの徹底度と読み取りの分離は、どの言語でも同じ設計を選べます。TypeScript で投影を作ることもできます。ここでは、**このリポジトリで選んだ設計**を採点しました。
- **実装の進み具合が、点に混ざります。** Scala は 18 件、TypeScript は 14 件のイベントで、Kotlin の 23 件に届いていません（3 章）。
- **点は 1 人の判断です。** 軸を増やせば、順位は変わります。保守のしやすさ、学習の曲線、実行の速さは、この比較に含めていません。

## 結び

コードから案内を生成する仕組みは、**言語が違っても、形をそろえられる**ことを、4 つの実装で確かめました。そろえられなかったところ（注釈の構造、事実の扱い、読み取りの作り方）は、**生成物が、その違いを正直に映します**。

設計の違いを隠さずに映せることが、案内の文書が信頼される条件です。比べたときに目につく違いは、欠けているのではなく、選んでいるのです。
