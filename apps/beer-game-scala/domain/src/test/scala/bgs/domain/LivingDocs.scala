package bgs.domain

import java.nio.file.{Files, Path}

/* 生きたドキュメントの生成（ADR-002）。行コメントの注釈（[[AnnotationScanner]]）とソースから、用語集・イベント一覧・コアのハイライト・
 * サイトシーイング・マップ 2 本・ガイドツアー 3 本を作る。追加の依存は無い（標準ライブラリだけ）。
 * 出力先は `docs/design/beer-game-scala/generated/`。通常の試験は、コミット済みの文書との一致を検査するだけで、
 * `-Dbgs.docs.update=true` のときだけ書き換える（`just livingdoc`）。 */

final case class EventRow(
    id: String,
    name: String,
    stream: String,
    trigger: String,
    fields: List[String],
    designName: Option[String]
)

final case class TermRow(name: String, code: String, definition: String, source: String)

final case class CoreContext(name: String, reason: String)

final case class Landmark(
    map: String,
    layer: String,
    description: String,
    kind: String,
    element: String,
    file: String
)

final case class TourStep(
    tour: String,
    rank: Int,
    stage: String,
    description: String,
    extras: List[String],
    kind: String,
    element: String,
    file: String
)

final case class MapDoc(
    map: String,
    file: String,
    title: String,
    summary: String,
    description: String,
    categories: List[(String, String)],
    withDependencies: Boolean = false
)

final case class TourDoc(
    tour: String,
    file: String,
    title: String,
    description: String,
    intro: String,
    withOperations: Boolean = false
)

object LivingDocs:
  val GeneratedNote: String =
    "この文書は、コードの注釈とソースから生成した。手で編集しない（試験 `LivingDocsSpec` が、コードとの不一致で失敗する）。" +
      "再生成: `just livingdoc`（`apps/beer-game-scala` で実行）。"

  val MaxCore = 10
  val MaxLandmarks = 10
  val MaxSteps = 10

  private val DesignDir = "docs/design/beer-game-scala"
  private val KotlinDesign = "docs/design/beer-game-kotlin/domain-model.md"
  private val GeneratedDir = s"$DesignDir/generated"
  private val RepoBlobBase =
    "https://github.com/k2works/case-study-beer-game-simulation/blob/develop"

  val updateMode: Boolean = sys.props.get("bgs.docs.update").contains("true")

  /** リポジトリのルート（`docs/design/beer-game-scala/domain-model.md` がある、最も近い上位のディレクトリ）。 */
  lazy val repoRoot: Path =
    Iterator
      .iterate(Option(Path.of("").toAbsolutePath))(_.flatMap(p => Option(p.getParent)))
      .takeWhile(_.isDefined)
      .flatten
      .find(p => Files.exists(p.resolve(s"$DesignDir/domain-model.md")))
      .getOrElse(sys.error(s"リポジトリのルートが見つからない（$DesignDir/domain-model.md がある上位のディレクトリ）"))

  def generatedFile(name: String): Path = repoRoot.resolve(s"$GeneratedDir/$name")

  def cell(text: String): String = text.replace("|", "\\|").replace("\n", " ")

  def sourceLink(file: String): String = s"[`$file`]($RepoBlobBase/$file)"

  lazy val found: List[Found] = AnnotationScanner.scan(repoRoot)

  private def tagged(tag: String): List[Found] = found.filter(_.tag == tag)

  // ---- イベント一覧 ----

  private val EventSources = List(
    (
      "GameEvent",
      "game",
      s"${AnnotationScanner.AppDir}/domain/src/main/scala/bgs/domain/Game.scala"
    ),
    (
      "SessionEvent",
      "session",
      s"${AnnotationScanner.AppDir}/domain/src/main/scala/bgs/domain/Session.scala"
    )
  )

  /** `enum <name>:` の直下（インデント 2）の `case` を、順に（名前と、括弧の中のフィールド名）で読む。 */
  def enumCases(source: String, enumName: String): List[(String, List[String])] =
    val lines = source.linesIterator.toVector
    val start = lines.indexWhere(_.startsWith(s"enum $enumName:"))
    if start < 0 then sys.error(s"enum $enumName が見つからない")
    val body = lines.drop(start + 1).takeWhile(l => l.isBlank || l.startsWith(" "))
    val CaseLine = """^ {2}case (\w+)(.*)$""".r
    body.zipWithIndex.collect { case (CaseLine(name, rest), at) =>
      val text = (rest +: body.drop(at + 1)).mkString("\n")
      name -> parameterNames(text)
    }.toList

  /** `(a: A, b: List[B])` の先頭の括弧の中から、パラメーター名を読む。括弧が無ければ空。 */
  def parameterNames(text: String): List[String] =
    if !text.startsWith("(") then Nil
    else
      val parts = List.newBuilder[String]
      val current = new StringBuilder
      var depth = 0
      var index = 0
      var closed = false
      while !closed && index < text.length do
        val c = text(index)
        if c == '(' || c == '[' then
          depth += 1
          if depth > 1 then current.append(c)
        else if c == ')' || c == ']' then
          depth -= 1
          if depth == 0 then closed = true else current.append(c)
        else if c == ',' && depth == 1 then
          parts += current.toString
          current.clear()
        else current.append(c)
        index += 1
      parts += current.toString
      parts.result().map(_.trim).filter(_.nonEmpty).map(_.takeWhile(_ != ':').trim)

  def events: List[EventRow] =
    val specs = tagged("event")
    val rows = EventSources.flatMap { (enumName, stream, file) =>
      enumCases(Files.readString(repoRoot.resolve(file)), enumName).map { (name, fields) =>
        val spec = specs
          .find(s => s.file == file && s.simple == name)
          .getOrElse(sys.error(s"$enumName.$name に // @event が無い（$file）"))
        EventRow(
          AnnotationScanner.arg(spec, 0),
          name,
          stream,
          AnnotationScanner.arg(spec, 1),
          fields,
          spec.args.lift(2)
        )
      }
    }
    val unattached = specs.filterNot(s => rows.exists(r => r.name == s.simple))
    if unattached.nonEmpty then
      sys.error(s"// @event が、イベントの case に付いていない: ${unattached.map(_.element)}")
    rows.sortBy(_.id)

  /** 設計書の表 `| EV-G08 | `CredentialRevoked` ...` から、ID → イベント名を読む。 */
  def designEvents(designText: String): Map[String, String] =
    val Row = """^\| (EV-[GS]\d+) \| `(\w+)`.*$""".r
    designText.linesIterator.collect { case Row(id, name) => id -> name }.toMap

  def designEventsOfDesign: Map[String, String] =
    designEvents(Files.readString(repoRoot.resolve(s"$DesignDir/domain-model.md")))

  def eventsMarkdown(events: List[EventRow], designOnly: Map[String, String]): String =
    val rows = events
      .map { e =>
        val name = e.designName.fold(s"`${e.name}`")(d => s"`${e.name}`（設計書: `$d`）")
        val fields = if e.fields.isEmpty then "なし" else e.fields.map(f => s"`$f`").mkString("、")
        s"| ${e.id} | $name | ${e.stream} | ${cell(e.trigger)} | $fields |"
      }
      .mkString("\n")
    val notImplemented =
      designOnly.toList.sorted.map((id, name) => s"- $id `$name`").mkString("\n") match
        case "" => "なし"
        case s  => s
    List(
      "# イベント一覧（生成）",
      "",
      GeneratedNote,
      "",
      s"実装済みのドメインイベント ${events.size} 種類。ID は[ドメインモデル設計](../domain-model.md)の「ドメインイベント」の表と同じで、",
      "名前が違うとき（注釈で、設計書の名前を明示したものを除く）、または実装にあって設計書の表に無いときは、試験が失敗する。",
      "ストリームとペイロードの項目は `enum` の宣言から、発生する条件は注釈 `// @event` から作る。",
      "Scala 版は投影の表を持たず、読み取りはイベントの再生で状態を作る（[CQRS のツアー](./cqrs-tour.md)）。",
      "",
      "| ID | イベント | ストリーム | 発生する条件（コマンド） | ペイロードの項目 |",
      "| :--- | :--- | :--- | :--- | :--- |",
      rows,
      "",
      "## 設計書にあり、まだ実装が無いイベント",
      "",
      notImplemented,
      ""
    ).mkString("\n")

  // ---- 用語集 ----

  def terms: List[TermRow] =
    tagged("term")
      .map(t =>
        TermRow(
          AnnotationScanner.arg(t, 0),
          t.element,
          AnnotationScanner.arg(t, 1),
          AnnotationScanner.arg(t, 2)
        )
      )
      .sortBy(_.name)

  def glossaryMarkdown(terms: List[TermRow]): String =
    val rows = terms
      .map(t =>
        s"| ${cell(t.name)} | `${cell(t.code)}` | ${cell(t.definition)} | ${cell(t.source)} |"
      )
      .mkString("\n")
    List(
      "# 用語集（生成）",
      "",
      GeneratedNote,
      "",
      s"注釈 `// @term` を付けた ${terms.size} 項目。これから書くコードと、案内に要る概念から付け始める（既存コードへの一括適用はしない）。",
      "全体のユビキタス言語は[ドメインモデル設計](../domain-model.md)の「ユビキタス言語」を参照する。",
      "",
      "| 用語 | コード上の名称 | 定義 | 出典 |",
      "| :--- | :--- | :--- | :--- |",
      rows,
      ""
    ).mkString("\n")

  // ---- コアのハイライト ----

  /** 設計書の表（`| コンテキスト | 分類 | 理由 | …`）から、分類が「中核」の行を、表の順に読む。 */
  def coreContexts(designText: String): List[CoreContext] =
    val Row = """^\| (.+?) \| 中核 \| (.+?) \|.*$""".r
    designText.linesIterator.collect { case Row(name, reason) => CoreContext(name, reason) }.toList

  def coreContextsOfDesign: List[CoreContext] =
    coreContexts(Files.readString(repoRoot.resolve(KotlinDesign)))

  def coreElements: List[Found] = tagged("core")

  def coreMarkdown(
      contexts: List[CoreContext],
      elements: List[Found],
      events: List[EventRow]
  ): String =
    val sections = contexts.flatMap { context =>
      val group =
        elements.filter(e => AnnotationScanner.arg(e, 0) == context.name).sortBy(_.element)
      val rows = group.map(e =>
        s"| ${e.kind} | `${e.element}` | ${sourceLink(e.file)} | ${cell(AnnotationScanner.arg(e, 1))} |"
      )
      List(
        s"## ${context.name}",
        "",
        s"中核の理由（設計書）: ${context.reason}",
        "",
        "| 種別 | 名前 | 場所 | なぜ核心か |",
        "| :--- | :--- | :--- | :--- |"
      ) ++ rows ++ List("")
    }
    val sessionEvents = events.filter(_.stream == "session").map(e => s"- ${e.id} `${e.name}`")
    (List(
      "# コアのハイライト（生成）",
      "",
      GeneratedNote,
      "",
      "**ここが核心。** このゲームの中核は、遅延と意思決定が変動を増幅する過程を忠実に計算すること（シミュレーション計算）と、",
      s"4 役割の入力を揃えて週を一度だけ確定すること（進行）。新しく参加する人は、まず下の ${elements.size} つを読む。",
      "",
      "選び方: 注釈 `// @core` を付けた概念だけを、コンテキストごとに示す（名前や場所は名指ししない。改名や移動に追従する）。",
      "中核かどうかは、[ドメインモデル設計](../domain-model.md)が引き継ぐ Kotlin 版の「境界付けられたコンテキストの分類」が正本で、",
      s"補完・一般のコンテキストの概念は載せない（試験が検出する）。付ける数は $MaxCore 個以内に絞る。",
      ""
    ) ++ sections ++ List(
      "コアが事実として残すイベント（session ストリーム。[イベント一覧](./events.md)）:",
      ""
    ) ++ sessionEvents ++ List("")).mkString("\n")

  // ---- サイトシーイング・マップ ----

  val mapDocs: List[MapDoc] = List(
    MapDoc(
      map = "architecture",
      file = "architecture-sightseeing-map.md",
      title = "アプリケーションアーキテクチャ",
      summary = "このアプリケーションの構造は、**核の純粋関数と、外側の薄い副作用の層**。",
      description = "アプリケーションの構造（核の純粋関数と、外側の薄い副作用の層）",
      categories = List(
        "核" -> "副作用を持たない純粋な規則。入力から結果を決める。テストが速く、同じ入力は同じ結果になる",
        "境界" -> "核と副作用の層の間の約束。副作用を関数の束に閉じ込め、テストでは同じ型の関数に差し替える",
        "組み立て" -> "本物の実装を束ねて、アプリケーションを起動する唯一の場所。他の層は、ここを知らない",
        "副作用" -> "HTTP・データベースなどの外界との接点。薄く保ち、規則は核へ寄せる"
      ),
      withDependencies = true
    ),
    MapDoc(
      map = "ddd",
      file = "ddd-sightseeing-map.md",
      title = "DDD",
      summary = "このアプリケーションの設計は、**戦略的設計（言葉と、力を注ぐ場所）と、戦術的設計（モデルの部品）**で読む。",
      description = "ドメイン駆動設計（戦略的設計と戦術的設計）",
      categories = List(
        "戦略的設計" -> "業務の言葉をそろえ、力を注ぐ場所（中核）を決める。何を作り込み、何を割り切るかの判断",
        "戦術的設計" -> "モデルの部品。集約・値オブジェクト・ドメインイベント・ドメインサービス"
      )
    )
  )

  def landmarks: List[Landmark] =
    tagged("landmark").map { t =>
      val head = AnnotationScanner.arg(t, 0).split("\\s+").toList
      head match
        case map :: layer :: Nil =>
          Landmark(map, layer, AnnotationScanner.arg(t, 1), t.kind, t.element, t.file)
        case _ => sys.error(s"@landmark の先頭は「地図 区分」（${t.file}）: ${head.mkString(" ")}")
    }

  /** ビルドの定義（`build.sbt`）から、モジュールごとの依存するモジュール（`dependsOn`。テストだけの依存は除く）。 */
  def moduleDependencies(buildText: String): List[(String, List[String])] =
    val Project = """lazy val (\w+) = \(project in file\("([\w-]+)"\)\)""".r
    val DependsOn = """\.dependsOn\(([^)]*)\)""".r
    val declared = Project.findAllMatchIn(buildText).toList
    val directories = declared.map(m => m.group(1) -> m.group(2)).toMap
    declared.zipWithIndex.map { (m, at) =>
      val end = declared.lift(at + 1).fold(buildText.length)(_.start)
      val block = buildText.substring(m.start, end)
      val dependencies = DependsOn
        .findFirstMatchIn(block)
        .map(_.group(1).split(",").map(_.trim).filterNot(_.contains("%")).toList)
        .getOrElse(Nil)
      m.group(2) -> dependencies.flatMap(directories.get)
    }

  def dependencyLines(buildText: String): List[String] =
    moduleDependencies(buildText)
      .filter((module, _) => AnnotationScanner.Modules.contains(module))
      .map((module, dependsOn) =>
        if dependsOn.isEmpty then s"- `$module` は、どのモジュールにも依存しない（最も内側）"
        else s"- `$module` は ${dependsOn.sorted.map(d => s"`$d`").mkString("、")} に依存する"
      )

  def mapMarkdown(doc: MapDoc, landmarks: List[Landmark], buildText: String): String =
    val order = doc.categories.map(_._1)
    val ofMap = landmarks
      .filter(_.map == doc.map)
      .sortBy(l => (order.indexOf(l.layer), l.element))
    val alias = ofMap.zipWithIndex.map((l, i) => l -> s"L${i + 1}").toMap
    val frames = doc.categories.flatMap { (category, _) =>
      val group = ofMap.filter(_.layer == category)
      if group.isEmpty then Nil
      else
        List(s"""package "$category" {""") ++ group.map(l => s"  [${l.element}] as ${alias(l)}") ++
          List("}")
    }
    val dependencies =
      if doc.withDependencies then
        List(
          "### 層の間の依存の向き",
          "",
          "ビルドの定義（`build.sbt` の `dependsOn`）から導いた、モジュールの依存。内側は、外側を知らない。",
          ""
        ) ++ dependencyLines(buildText) ++ List("")
      else Nil
    val sections = doc.categories.flatMap { (category, meaning) =>
      val group = ofMap.filter(_.layer == category)
      if group.isEmpty then Nil
      else
        List(s"### $category", "", meaning, "") ++ group.flatMap(l =>
          List(
            s"#### `${l.element}`（${l.kind}）",
            "",
            cell(l.description),
            "",
            s"場所: ${sourceLink(l.file)}",
            ""
          )
        )
    }
    (List(
      s"# サイトシーイング・マップ（生成）: ${doc.title}",
      "",
      GeneratedNote,
      "",
      s"${doc.summary}まず見るべき場所を、${ofMap.size} つに絞って示す。",
      "見どころは、注釈 `// @landmark` を付けた要素を、ソースの走査で集めたもの（名前や場所は名指ししない）。",
      "順序は付けない（処理の流れを順にたどるには、[ガイドツアー](./cqrs-tour.md)を使う）。",
      "",
      "## 全体の構成",
      "",
      "見どころを、区分ごとの枠に並べる（順序は付けない。枠の間に矢印は引かない）。",
      "",
      "```plantuml",
      "@startuml",
      "left to right direction"
    ) ++ frames ++ List("@enduml", "```", "") ++ dependencies ++ sections).mkString("\n")

  // ---- ガイドツアー ----

  val tourDocs: List[TourDoc] = List(
    TourDoc(
      tour = "cqrs",
      file = "cqrs-tour.md",
      title = "CQRS",
      description = "コマンド側・イベントの保存・問い合わせ側の流れを、注釈 // @tour から動的に選び出し、rank の順に案内する。" +
        "処理の流れを追いたい開発者が、順に読む入口になる。手で編集しない。",
      intro = "処理の流れを、コマンド側 → イベントの保存 → 問い合わせ側の順に案内する（Scala 版の読み取りは、投影の表ではなくイベントの再生）。"
    ),
    TourDoc(
      tour = "event-sourcing",
      file = "event-sourcing-tour.md",
      title = "イベントソーシング",
      description = "状態を保存せず、事実（イベント）だけを残し、再生して状態を取り戻す流れを、注釈 // @tour から動的に選び出して案内する。手で編集しない。",
      intro = "状態を保存せず、事実（イベント）だけを残して、再生で状態を取り戻す流れを、事実を決める → 事実を残す → 状態を取り戻すの順に案内する。"
    ),
    TourDoc(
      tour = "walking-skeleton",
      file = "walking-skeleton-tour.md",
      title = "ウォーキングスケルトン",
      description = "最初の縦の切片（1 ゲーム・4 役割・1 週）を、準備とプレイの操作の順に、注釈 // @tour から動的に選び出して案内する。" +
        "各操作の API の経路と発行するイベントを添える。手で編集しない。",
      intro = "最初の縦の切片（1 ゲーム・4 役割・1 週）を、準備（作成・参加・割り当て・開始）とプレイ（入力・確定・状態の表示）の操作の順に案内する。",
      withOperations = true
    )
  )

  def steps: List[TourStep] =
    tagged("tour").map { t =>
      val head = AnnotationScanner.arg(t, 0).split("\\s+").toList
      head match
        case tour :: rank :: stage :: Nil if rank.forall(_.isDigit) =>
          TourStep(
            tour,
            rank.toInt,
            stage,
            AnnotationScanner.arg(t, 1),
            t.args.drop(2),
            t.kind,
            t.element,
            t.file
          )
        case _ => sys.error(s"@tour の先頭は「ツアー 順位 区分」（${t.file}）: ${head.mkString(" ")}")
    }

  /** 操作の関数名と、仕様の操作の ID が違うもの（問い合わせの入口は、状態の取得の操作）。 */
  private val OperationAlias = Map("sessionStateView" -> "getSessionState")

  /** `openapi.yaml` から、操作の ID に対する「メソッド パス」を読む。 */
  def httpOf(openApi: String, operationId: String): String =
    val PathLine = """^ {2}(/\S*):$""".r
    val MethodLine = """^ {4}(get|post|put|delete|patch):$""".r
    val OperationLine = """^ {6}operationId: (\w+).*$""".r
    var path = ""
    var method = ""
    var hit = Option.empty[String]
    openApi.linesIterator.foreach {
      case PathLine(p)                                           => path = p
      case MethodLine(m)                                         => method = m
      case OperationLine(id) if id == operationId && hit.isEmpty =>
        hit = Some(s"${method.toUpperCase} $path")
      case _ => ()
    }
    hit.getOrElse(sys.error(s"openapi.yaml に操作 $operationId が無い（ツアーのステップと、仕様の操作が対応しない）"))

  def operationLines(step: TourStep, events: List[EventRow], openApi: String): List[String] =
    step.element.split('.').toList match
      case "Api" :: function :: Nil =>
        val operationId = OperationAlias.getOrElse(function, function)
        val command = function.capitalize
        val emitted = events.filter(_.trigger.startsWith(command))
        List(
          s"API: `${httpOf(openApi, operationId)}`（操作 `$operationId`）",
          "",
          "発行するイベント: " + (emitted.map(e => s"${e.id} `${e.name}`").mkString("、") match
            case "" => "なし（問い合わせ）"
            case s  => s),
          ""
        )
      case _ => Nil

  def tourMarkdown(
      doc: TourDoc,
      steps: List[TourStep],
      events: List[EventRow],
      openApi: String
  ): String =
    val ordered = steps.filter(_.tour == doc.tour).sortBy(_.rank)
    val alias = ordered.zipWithIndex.map((s, i) => s -> s"S${i + 1}").toMap
    val stageOrder = ordered.map(_.stage).distinct
    val frames = stageOrder.flatMap { stage =>
      List(s"""package "$stage" {""") ++
        ordered
          .filter(_.stage == stage)
          .map(s => s"""  rectangle "${s.rank}. ${s.element}" as ${alias(s)}""") ++
        List("}")
    }
    val arrows = ordered.zip(ordered.drop(1)).map((a, b) => s"${alias(a)} --> ${alias(b)}")
    val stages = stageOrder.flatMap { stage =>
      List(s"### $stage", "") ++ ordered.filter(_.stage == stage).flatMap { s =>
        List(s"#### ${s.rank}. `${s.element}`（${s.kind}）", "", cell(s.description), "") ++
          (if doc.withOperations then operationLines(s, events, openApi) else Nil) ++
          s.extras.flatMap(x => List(x, "")) ++
          List(s"場所: ${sourceLink(s.file)}", "")
      }
    }
    (List(
      s"# ガイドツアー（生成）: ${doc.title}",
      "",
      GeneratedNote,
      "",
      s"${doc.intro}（${ordered.size} ステップ）",
      "ステップは、注釈 `// @tour` を付けた要素を、ソースの走査で集めて、rank の順に並べたもの（名前や場所は名指ししない）。",
      "各ステップの説明は、注釈から取り出す。コマンドとイベントの対応は[イベント一覧](./events.md)を参照する。",
      "",
      "## 全体の流れ",
      "",
      "図の矢印は、読む順序を示す（実行時の呼び出しの順とは限らない。たとえば、問い合わせ側はイベントを読むだけで、書き込みの後続ではない）。",
      "",
      "```plantuml",
      "@startuml",
      "left to right direction"
    ) ++ frames ++ arrows ++ List("@enduml", "```", "") ++ stages).mkString("\n")

  // ---- 文書の書き出しと照合 ----

  def mapFrontMatter(doc: MapDoc): String =
    List(
      "---",
      "type: Design",
      s"""title: "サイトシーイング・マップ（生成）: ${doc.title}"""",
      s"""description: "${doc.description}の見どころを、注釈 // @landmark から動的に選び出し、順序なしで区分ごとに示す。まず見るべき場所の地図。手で編集しない。"""",
      "tags: [design, generated]",
      "status: draft",
      "---"
    ).mkString("\n")

  def tourFrontMatter(doc: TourDoc): String =
    List(
      "---",
      "type: Design",
      s"""title: "ガイドツアー（生成）: ${doc.title}"""",
      s"""description: "${doc.description}"""",
      "tags: [design, generated]",
      "status: draft",
      "---"
    ).mkString("\n")

  def simpleFrontMatter(title: String, description: String): String =
    List(
      "---",
      "type: Design",
      s"""title: "$title"""",
      s"""description: "$description"""",
      "tags: [design, generated]",
      "status: draft",
      "---"
    ).mkString("\n")

  /** フロントマター（`---` で囲んだ先頭の部分）を除いた本文。 */
  def body(text: String): String =
    val lines = text.replace("\r\n", "\n").split("\n", -1).toList
    if !lines.headOption.contains("---") then lines.mkString("\n")
    else
      val end = lines.drop(1).indexOf("---")
      if end < 0 then lines.mkString("\n")
      else lines.drop(end + 2).mkString("\n").dropWhile(_ == '\n')

  /** 更新モードでは書き（既存のフロントマターは保つ）、いずれのモードでも、コミット済みの本文を返す。 */
  def committedBody(file: Path, generated: String, frontMatter: String): String =
    if updateMode then
      val head =
        if Files.exists(file) then
          val text = Files.readString(file)
          text.substring(0, text.length - body(text).length)
        else s"$frontMatter\n\n"
      Files.createDirectories(file.getParent)
      val _ = Files.writeString(file, head + generated)
    body(Files.readString(file))
