---
type: Article
title: "2. 注釈の方式"
description: "Kotlin のアノテーション、Rust の doc コメント、Scala の行コメント、TypeScript の JSDoc タグを比べる。"
tags: [article, living-documentation]
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-12-24T11:00:00Z }
---

# 2. 注釈の方式

4 言語は、同じ情報（「ここは DDD の集約」「ここは核の計算」）を、別の方法で宣言します。

| 言語 | 注釈の形 | 取り出し方 | 方式の記録 |
| :--- | :--- | :--- | :--- |
| Kotlin | アノテーション（`@KeyLandmark` など） | 注釈はソースの文字列から読む。イベントの一覧だけは、sealed の部分型（`permittedSubclasses`）から取る | ADR-018 |
| Rust | doc コメント `/// @landmark …` | ソースの文字列走査（標準ライブラリだけ） | ADR-002 |
| Scala | 行コメント `// @landmark …` | ソースの文字列走査 | ADR-002（承認待ち） |
| TypeScript | JSDoc タグ `@landmark …` | ソースの文字列走査 | 設計書の index |

## Kotlin: 型のあるアノテーション

Kotlin だけが、コンパイラが検査する注釈を持ちます。`Documentation.kt` に、`Term`・`CoreConcept`・`GuidedTour`・`KeyLandmark`・`EventSpec` の 5 つが定義され、どれも `@Retention(AnnotationRetention.RUNTIME)` です。

ただし生成器は、リフレクションで注釈を読みません。注釈は domain・application・adapter にまたがるので、`AnnotationScanner` が各モジュールの `src/main` の `.kt` を走査し、注釈の引数を文字列として取ります。追加の依存はありません。リフレクションを使うのは、イベントの一覧を作るときの `permittedSubclasses` だけです。

```kotlin
@KeyLandmark(
    map = "ドメイン駆動設計（DDD）",
    layer = "戦術的設計",
    description = "集約（進行）。イベントの畳み込みで復元し、4 役割の入力を揃えて週を一度だけ確定する整合性の境界",
)
sealed interface SessionState {
```

出典: `apps/beer-game-kotlin/domain/src/main/kotlin/beergame/domain/Session.kt`

引数の名前が間違っていればコンパイルが通りません。**注釈の書き間違いが、生成より前に見つかる**のが利点です。

## Rust: doc コメントの中のタグ

Rust には、実行時に取り出せる注釈がありません。そこで doc コメントの行頭に、`@種別 項目 | 説明` を書きます。1 つの宣言に、複数のタグを並べられます。

```rust
/// @tour event-sourcing 10 事実を決める | 規則を判断して、起きた事実（イベント）を決める。状態は書き換えず、事実だけを返
/// @landmark ddd 戦術的設計 | 集約の規則。状態とコマンドから、事実（イベント）か誤りを返す。状態は書き換えない
/// @landmark architecture 核 | 進行の規則の全部。入出力も時計も持たない純粋関数なので、規則を表にして網羅的に試せる
```

出典: `apps/beer-game-rust/crates/domain/src/session.rs`（`decide_session` の doc コメント。1 行目の説明は、長いため途中までの抜粋）

生成器は `crates/livingdoc/` にあり、標準ライブラリだけに依存します（ADR-002）。

## Scala: 行コメントの中のタグ

Scala は、scaladoc ではなく**行コメント** `// @…` を使います。宣言の直前に 1 行で書きます。

```scala
// @landmark ddd 戦略的設計 | ユビキタス言語。業務の言葉（役割）を型にし、コードと会話の言葉をそろえる。用語集は、注釈からここへ戻れる
enum Role:
  case Factory, Distributor, Wholesaler, Retailer
```

出典: `apps/beer-game-scala/domain/src/main/scala/bgs/domain/Role.scala`

方式は ADR-002 に記録していますが、**承認待ち**です。AI は `verified` を付けません。

## TypeScript: JSDoc のタグ

TypeScript は JSDoc の中に書きます。タグ名は `@guidedTour`・`@landmark` などで、区切りは `|` ではなく空白です。

```typescript
 * @landmark architecture 核 副作用の無い計算。時刻・DB・乱数に依存しない純粋関数なので、テストが速く、同じ入力は同じ結果になる。
```

出典: `apps/beer-game-ts/src/domain/simulate-week.ts`（`simulateWeek` の JSDoc の 1 行）

## 走査器を読む

注釈を集める部品を、4 言語で読み比べます。どれも「注釈を見つけ、**直後の宣言**に結び付ける」処理で、同じ形をしています。

```mermaid
flowchart TD
    A[ソースを読む] --> B{注釈の行か}
    B -- はい --> C{未知の種類か}
    C -- はい --> X1[失敗: 未知の注釈]
    C -- いいえ --> D[溜める pending]
    D --> A
    B -- いいえ --> E{溜めた注釈があるか}
    E -- いいえ --> A
    E -- はい --> F{コメントや他の注釈か}
    F -- はい --> A
    F -- いいえ --> G{宣言か}
    G -- はい --> H[溜めた注釈を宣言に結び付けて集める]
    H --> A
    G -- いいえ --> X2[失敗: 注釈の直後に宣言が無い]
```

図の読み方:

- 走査器は、「溜めて、次の宣言で吐き出す」状態機械です。Kotlin は文字列の位置、Rust と Scala は行を単位にします（TypeScript は JSDoc のブロック単位）。
- 失敗が 2 通りあります。未知の注釈（Scala の走査器で確認）と、直後に宣言が無い注釈（Kotlin・Rust・Scala の走査器で確認）です。
- 注釈と宣言の間に挟んでよいのは、コメントと他の注釈（属性）だけです。空行は、Rust では失敗になります。

### Kotlin: 注釈の開き括弧を探し、閉じ括弧まで読む

注釈の定義（`Documentation.kt`）は次のとおりです。`@Repeatable` で、1 つの宣言に複数付けられます。

```kotlin
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@Repeatable
@MustBeDocumented
annotation class GuidedTour(
    val name: String,
    val rank: Int,
    val stage: String,
    val description: String,
)
```

走査器（`AnnotationScanner.kt`）は、`@GuidedTour(` という文字列を探し、対応する閉じ括弧までを引数の本文として取ります。

```kotlin
fun parse(
    source: String,
    file: String,
    annotation: String,
): List<FoundAnnotation> {
    val marker = "@$annotation("
    val found = mutableListOf<FoundAnnotation>()
    var from = source.indexOf(marker)
    while (from >= 0) {
        val argsStart = from + marker.length
        val argsEnd = closingParenthesis(source, argsStart, annotation)
        val (kind, element) = nextDeclaration(source.substring(argsEnd + 1), annotation)
        found += FoundAnnotation(source.substring(argsStart, argsEnd), kind, element, file)
        from = source.indexOf(marker, argsEnd)
    }
    return found
}
```

読みどころ:

- `marker` を `indexOf` で探すだけで、構文木は作りません。**引数は名前つきで、値は文字列リテラル**と決めているから、これで足ります。
- `nextDeclaration` が、注釈の直後の宣言（他の注釈を挟んでもよい）を探します。見つからなければ失敗します。
- 閉じ括弧を探す `closingParenthesis` は、**文字列リテラルの中の括弧**を数えません。説明文に `)` が入っていても、注釈は途中で切れません。

  ```kotlin
  var depth = 1
  var inString = false
  var index = start
  while (index < source.length) {
      val c = source[index]
      when {
          inString && c == '\\' -> index++
          c == '"' -> inString = !inString
          !inString && c == '(' -> depth++
          !inString && c == ')' && --depth == 0 -> return index
      }
      index++
  }
  error("@$annotation の閉じ括弧が見つからない")
  ```

- 宣言の判定は、修飾子を読み飛ばす正規表現 `^\s*(?:(?:internal|private|…)\s+)*(fun|class|interface|object)\s+…` です。

### Rust: 1 行ずつ読み、状態を持つ

Rust の `scan_source`（`crates/livingdoc/src/scan.rs`）は、行を順に読みます。

```rust
for (index, raw) in lines.iter().enumerate() {
    let line_no = index + 1;
    let trimmed = raw.trim_start();
    let indent = raw.len() - trimmed.len();
    if let Some(doc) = trimmed.strip_prefix("///") {
        if let Some(body) = doc.trim().strip_prefix('@') {
            pending.push(parse_tag(file, line_no, body)?);
        }
        continue;
    }
    if trimmed.starts_with("#[") || trimmed.starts_with("//") {
        continue;
    }
    if trimmed.is_empty() {
        if let Some((kind, _, at)) = pending.first() {
            return Err(Error::new(format!(
                "{file}:{at}: 注釈 @{kind} の直後に要素が無い（空行で切れている）"
            )));
        }
        continue;
    }
```

読みどころ:

- `///` の行で、`@` で始まるものだけを `pending` に溜めます。通常の doc コメントは無視します。
- `#[…]`（属性）と通常のコメントは読み飛ばします。注釈と宣言の間に属性があっても、結び付きます。
- **空行で切れた注釈は、エラー**です。注釈が宣言の直前にあることを、走査器が強制します。
- 戻り値は `Result` で、`?` でエラーを返します。`unwrap` は使いません（7 章で見る lint が禁じています）。

### Scala: パターンマッチで行を分類する

Scala の走査器（`domain/src/test/scala/bgs/domain/AnnotationScanner.scala`）は、行の種類をパターンマッチで分けます。

```scala
private val TagLine = """^\s*//\s*@(\w+)\s+(.*?)\s*$""".r

line match
  case TagLine(tag, body) if KnownTags.contains(tag) =>
    pending += tag -> body.split(" \\| ").map(_.trim).toList
    hasPending = true
  case TagLine(tag, _) =>
    sys.error(s"未知の注釈 @$tag（$file:${index + 1}）")
  case _ if !hasPending => ()
  case _                =>
    val trimmed = line.trim
    if trimmed.startsWith("/*") then
      // scaladoc とブロックコメントは、終わりの行まで読み飛ばす
      while !lines(index).contains("*/") do index += 1
    else if trimmed.startsWith("//") || trimmed.startsWith("@") then ()
    else
      line match
        case Declaration(indent, keyword, name) =>
          val kind = if keyword == "def" then "関数" else "型"
          val element = enclosing(lines, index, indent.length).fold(name)(c => s"$c.$name")
```

読みどころ:

- 正規表現 `TagLine` が、`// @種別 本文` を 1 行で捉えます。本文は ` | ` で区切ります。
- **未知の種類の注釈は、`sys.error` で失敗**にします。書き間違いは、ここで見つかります（Kotlin ではコンパイラが見つけます）。
- `enclosing` が、囲む `object`・`class` を探し、`Api.createGame` のような**修飾名**を作ります。Scala のツアーの見どころが `Api.createGame` と表示されるのは、このためです。

### TypeScript: JSDoc を正規表現で切り出す

TypeScript の `findTagged`（`scripts/lib/guided-tour.ts`）は、JSDoc ブロックを正規表現で切り出し、行ごとにタグを探します。

```typescript
export function findTagged(source: string, tag: string): Tagged[] {
  const out: Tagged[] = [];
  for (const match of source.matchAll(COMMENT)) {
    const lines = match[1]!
      .split('\n')
      .map((l) => l.replace(/^\s*\*?\s?/, '').trim());
    const declared = declarationAfter(source, match.index! + match[0].length);
    // 1 つの宣言に、同じタグを複数付けられる（別のツアーや地図に載せるため）
    lines.forEach((line, at) => {
      if (line !== tag && !line.startsWith(`${tag} `)) return;
      out.push({
        head: line.slice(tag.length).trim(),
        rest: takeContinuation(lines.slice(at + 1)),
        declared,
        symbol: declared?.symbol ?? null,
      });
    });
  }
  return out;
}
```

読みどころ:

- `forEach` で**全ての行**を見て、タグに合うものを全部 `out` に入れます。以前は最初の 1 つで止まっていて、1 宣言に複数のタグを付けると落ちる不具合でした。コメントの「1 つの宣言に、同じタグを複数付けられる」は、その修正の跡です。
- `takeContinuation` が、タグの次の行以降の続きを取ります。JSDoc は複数行に折り返せるので、説明の続きを拾う必要があります。
- `match[1]!` の `!` は、正規表現の捕獲が必ず存在する前提を、型に伝えています。

### 4 つを読み比べる

| 観点 | Kotlin | Rust | Scala | TypeScript |
| :--- | :--- | :--- | :--- | :--- |
| 走査の単位 | 文字列の位置（`indexOf`） | 行 | 行 | 正規表現で切った JSDoc ブロック |
| 状態 | 位置 | `pending`（溜めた注釈） | `pending` と `hasPending` | 無し（ブロックごとに完結） |
| 宣言への結び付け | `nextDeclaration` | `parse_item` | `Declaration` の正規表現 | `declarationAfter` |
| 失敗の返し方 | 例外 | `Result` と `?` | `sys.error` | `throw new Error` |

## 比べる

| 観点 | Kotlin | Rust | Scala | TypeScript |
| :--- | :--- | :--- | :--- | :--- |
| 書き間違いの検出 | コンパイル時（引数の名前と型） | 生成時の検査 | 生成時の検査 | 生成時の検査 |
| 1 宣言に複数の注釈 | `@Repeatable` を付けた注釈（`GuidedTour`・`KeyLandmark`） | doc コメントに複数行 | 行コメントを複数行 | JSDoc に複数行 |
| 区切り | 名前付き引数 | 空白と `\|` | 空白と `\|` | 空白 |
| 取り出す対象 | `.kt` のソース | `.rs` のソース | `.scala` のソース | `.ts` のソース |

TypeScript では、1 つの宣言に同じタグを複数付けると、最初の 1 つしか拾わない不具合がありました。生成器を直し、試験を足してあります。注釈の方式は、「複数付けたときに全部拾えるか」を最初に試すと、不具合を見つけやすいです。

## この章のまとめ

- Kotlin だけが、型のあるアノテーションを使う。書き間違いはコンパイルで見つかる。
- 他の 3 言語は、コメントの中のタグを走査する。検査は生成時に行う。
- 取り出し方は 4 言語とも、ソースの文字列の走査である。違いは、注釈の書き間違いをコンパイラが見つけるか（Kotlin）、生成器が見つけるか（他の 3 言語）にある。
- どの方式でも、**注釈はコードの隣に置く**。改名や移動に追従させるためである。
