package bgs.domain

import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters.*

/* 生きたドキュメントの注釈（行コメント `// @term …`・`@event`・`@core`・`@tour`・`@landmark`）を、ソースの文字列から読む部品。
 * 注釈は domain・application・adapter・app にまたがるので、リフレクションではなく各モジュールの `src/main/scala` を走査する。
 * 注釈は、直後の宣言（scaladoc・別の注釈・`@` 付きの行を挟んでもよい）に結び付く。方式は ADR-002。 */

/** 走査で見つけた注釈 1 つ。[[args]] は ` | ` で区切った項目、[[kind]] は「関数」か「型」、[[simple]] は宣言の名前、 [[element]]
  * は囲む型を前置した名前（`Api.saveDecision`）、[[file]] はリポジトリからの相対パス。
  */
final case class Found(
    tag: String,
    args: List[String],
    kind: String,
    simple: String,
    element: String,
    file: String
)

object AnnotationScanner:
  val AppDir = "apps/beer-game-scala"
  val Modules = List("domain", "application", "adapter-persistence", "adapter-http", "app")
  val KnownTags = Set("term", "event", "core", "tour", "landmark")

  private val TagLine = """^\s*//\s*@(\w+)\s+(.*?)\s*$""".r
  private val Declaration =
    """^(\s*)(?:(?:private|protected|final|sealed|abstract|case|opaque|inline|implicit|override|lazy|transparent|open)\s+)*(def|class|object|trait|enum|type|val|case)\s+(\w+).*$""".r
  private val Container =
    """^(\s*)(?:(?:private|final|sealed|abstract|case|opaque|open)\s+)*(?:object|class|trait|enum)\s+(\w+).*$""".r

  /** すべてのモジュールの `src/main/scala` の `.scala` を、順に読んで、注釈を集める。 */
  def scan(root: Path): List[Found] =
    Modules
      .map(module => root.resolve(s"$AppDir/$module/src/main/scala"))
      .filter(Files.exists(_))
      .flatMap(dir =>
        Files.walk(dir).iterator().asScala.filter(_.toString.endsWith(".scala")).toList
      )
      .sorted
      .flatMap(path =>
        parse(Files.readString(path), root.relativize(path).toString.replace('\\', '/'))
      )

  /** 1 つのソースから、注釈をすべて読む。未知の注釈と、直後に宣言の無い注釈は、失敗にする。 */
  def parse(source: String, file: String): List[Found] =
    val lines = source.linesIterator.toVector
    val found = List.newBuilder[Found]
    val pending = List.newBuilder[(String, List[String])]
    var hasPending = false
    var index = 0
    while index < lines.length do
      val line = lines(index)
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
                pending
                  .result()
                  .foreach((tag, args) => found += Found(tag, args, kind, name, element, file))
                pending.clear()
                hasPending = false
              case _ =>
                sys.error(s"注釈の直後に宣言が見つからない（$file:${index + 1}）: $trimmed")
      index += 1
    if hasPending then sys.error(s"ファイルの末尾に、宣言の無い注釈がある（$file）")
    found.result()

  /** [[from]] 行より上で、インデントが [[indent]] より浅い、最も近い囲む型（object・class・trait・enum）の名前。 */
  private def enclosing(lines: Vector[String], from: Int, indent: Int): Option[String] =
    lines
      .take(from)
      .reverseIterator
      .collectFirst { case Container(i, name) if i.length < indent => name }

  /** 注釈の項目 [[position]] 番目。無ければ、注釈の書き方がずれているので失敗にする。 */
  def arg(found: Found, position: Int): String =
    found.args
      .lift(position)
      .getOrElse(sys.error(s"@${found.tag} の項目 ${position + 1} が無い（${found.file}）"))
