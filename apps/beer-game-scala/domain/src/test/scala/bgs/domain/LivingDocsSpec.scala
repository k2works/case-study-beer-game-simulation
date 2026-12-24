package bgs.domain

import java.nio.file.Files

/** 生きたドキュメント（ADR-002）。注釈とソースから作った 8 本の文書が、コミット済みの `generated/` と一致すること、
  * 注釈の数・区分・順序・設計書との対応が崩れていないことを検査する。再生成は `just livingdoc`。
  */
class LivingDocsSpec extends munit.FunSuite:

  private def check(file: String, generated: String, frontMatter: String): Unit =
    val committed = LivingDocs.committedBody(LivingDocs.generatedFile(file), generated, frontMatter)
    assertEquals(
      committed,
      generated,
      s"$file がコードの注釈と一致しない。`just livingdoc` で再生成する"
    )

  private lazy val events = LivingDocs.events
  private lazy val buildText =
    Files.readString(LivingDocs.repoRoot.resolve("apps/beer-game-scala/build.sbt"))
  private lazy val openApi =
    Files.readString(LivingDocs.repoRoot.resolve("apps/beer-game-contracts/openapi.yaml"))

  // ---- 走査器 ----

  test("注釈は、scaladoc と別の注釈を挟んでも、直後の宣言に結び付く") {
    val source =
      """object Api:
        |  // @tour cqrs 10 コマンド側 | 入口
        |  // @landmark architecture 境界 | 約束
        |  /** 説明 */
        |  @inline
        |  def saveDecision(x: Int): Int = x
        |""".stripMargin
    val parsed = AnnotationScanner.parse(source, "Api.scala")
    assertEquals(parsed.map(_.tag), List("tour", "landmark"))
    assertEquals(parsed.map(_.element).distinct, List("Api.saveDecision"))
    assertEquals(parsed.map(_.kind).distinct, List("関数"))
    assertEquals(parsed.head.args, List("cqrs 10 コマンド側", "入口"))
  }

  test("enum の case と、トップレベルの宣言を読む") {
    val source =
      """// @term 週 | 進行の単位 | AC1
        |final case class Week(value: Int)
        |
        |enum GameEvent:
        |  // @event EV-G01 | CreateGame
        |  /** doc */
        |  case GameCreated(
        |      gameId: Int
        |  )
        |""".stripMargin
    val parsed = AnnotationScanner.parse(source, "X.scala")
    assertEquals(parsed.map(_.element), List("Week", "GameEvent.GameCreated"))
    assertEquals(parsed.map(_.kind), List("型", "型"))
  }

  test("未知の注釈と、宣言の無い注釈は、失敗にする") {
    List(
      "// @unknown x\nval a = 1\n",
      "// @term a | b | c\n\nval a = 1\n",
      "val a = 1\n// @term a | b | c\n"
    ).foreach { source =>
      val _ = intercept[RuntimeException](AnnotationScanner.parse(source, "X.scala"))
    }
  }

  test("enum の case とパラメーター名を、ソースから読む") {
    val source =
      """enum E:
        |  case A(x: Int, y: List[(Int, Int)])
        |  case B
        |  case C(
        |      z: Map[String, Int]
        |  )
        |
        |  def name: String = this match
        |    case E.A(_, _) => "A"
        |""".stripMargin
    assertEquals(
      LivingDocs.enumCases(source, "E"),
      List("A" -> List("x", "y"), "B" -> Nil, "C" -> List("z"))
    )
  }

  test("ビルドの定義から、モジュールの依存を読む（テストだけの依存は除く）") {
    val build =
      """lazy val domain = (project in file("domain"))
        |  .settings(x)
        |lazy val application = (project in file("application"))
        |  .dependsOn(domain)
        |lazy val adapterPersistence = (project in file("adapter-persistence"))
        |  .dependsOn(application, domain % "test->test")
        |""".stripMargin
    assertEquals(
      LivingDocs.moduleDependencies(build),
      List(
        "domain" -> Nil,
        "application" -> List("domain"),
        "adapter-persistence" -> List("application")
      )
    )
  }

  // ---- イベント一覧・用語集 ----

  test("イベントの全 case に @event があり、ID は形式どおりで重複しない") {
    val ids = events.map(_.id)
    assertEquals(ids.distinct, ids, "ID が重複している")
    events.foreach(e => assert(e.id.matches("EV-[GS]\\d{2}"), s"${e.name} の ID が不正: ${e.id}"))
    events.foreach(e =>
      assertEquals(e.id.charAt(3) == 'G', e.stream == "game", s"${e.name} の ID とストリームが合わない")
    )
  }

  test("イベントの ID と名前は、設計書の表と一致する（意図した差は注釈で明示する）") {
    val design = LivingDocs.designEventsOfDesign
    events.foreach { e =>
      assertEquals(
        design.get(e.id),
        Some(e.designName.getOrElse(e.name)),
        s"${e.id} ${e.name} が設計書の表と合わない"
      )
    }
  }

  test("イベント一覧が、コミット済みの文書と一致する") {
    val design = LivingDocs.designEventsOfDesign
    val designOnly = design.filterNot((id, _) => events.exists(_.id == id))
    check(
      "events.md",
      LivingDocs.eventsMarkdown(events, designOnly),
      LivingDocs.simpleFrontMatter(
        "イベント一覧（生成）",
        "ドメインイベントの一覧。コードの注釈とソースから生成した。手で編集しない。"
      )
    )
  }

  test("用語は一意で、用語集が、コミット済みの文書と一致する") {
    val terms = LivingDocs.terms
    assertEquals(terms.map(_.name).distinct, terms.map(_.name), "用語が重複している")
    assert(terms.nonEmpty)
    check(
      "glossary.md",
      LivingDocs.glossaryMarkdown(terms),
      LivingDocs.simpleFrontMatter(
        "用語集（生成）",
        "ユビキタス言語の用語・定義・出典。注釈 // @term から生成した。手で編集しない。"
      )
    )
  }

  // ---- コアのハイライト ----

  test("コアは、設計書の「中核」のコンテキストだけで、10 個以内。中核のコンテキストにそれぞれ付く") {
    val contexts = LivingDocs.coreContextsOfDesign
    val elements = LivingDocs.coreElements
    assert(contexts.nonEmpty, "設計書に中核のコンテキストが無い")
    assert(elements.size <= LivingDocs.MaxCore, s"@core が ${elements.size} 個ある")
    elements.foreach(e =>
      assert(
        contexts.exists(_.name == AnnotationScanner.arg(e, 0)),
        s"${e.element} のコンテキスト「${AnnotationScanner.arg(e, 0)}」は、設計書の中核ではない"
      )
    )
    contexts.foreach(c =>
      assert(
        elements.exists(e => AnnotationScanner.arg(e, 0) == c.name),
        s"中核「${c.name}」に @core が無い"
      )
    )
  }

  test("コアのハイライトが、コミット済みの文書と一致する") {
    check(
      "core-highlight.md",
      LivingDocs.coreMarkdown(LivingDocs.coreContextsOfDesign, LivingDocs.coreElements, events),
      LivingDocs.simpleFrontMatter(
        "コアのハイライト（生成）",
        "ドメインの中核（シミュレーション計算と進行）の主要な概念を、注釈 // @core から動的に選び出して示す案内。新しく参加する開発者が、まず読むコードの入口になる。手で編集しない。"
      )
    )
  }

  // ---- サイトシーイング・マップ ----

  LivingDocs.mapDocs.foreach { doc =>
    test(s"マップ「${doc.title}」は、見どころが 5〜${LivingDocs.MaxLandmarks} 個で、区分が定義の中にあり、文書と一致する") {
      val ofMap = LivingDocs.landmarks.filter(_.map == doc.map)
      assert(ofMap.size >= 5 && ofMap.size <= LivingDocs.MaxLandmarks, s"見どころが ${ofMap.size} 個")
      ofMap.foreach(l =>
        assert(doc.categories.exists(_._1 == l.layer), s"${l.element} の区分「${l.layer}」が定義に無い")
      )
      if doc.withDependencies then
        doc.categories.foreach((category, _) =>
          assert(ofMap.exists(_.layer == category), s"区分「$category」に見どころが無い")
        )
      check(
        doc.file,
        LivingDocs.mapMarkdown(doc, LivingDocs.landmarks, buildText),
        LivingDocs.mapFrontMatter(doc)
      )
    }
  }

  test("すべての @landmark は、定義したマップのどれかに属する") {
    val known = LivingDocs.mapDocs.map(_.map).toSet
    LivingDocs.landmarks.foreach(l =>
      assert(known.contains(l.map), s"${l.element} のマップ「${l.map}」が未定義")
    )
  }

  test("層の依存の向きは、内側から外側へ（domain はどれにも依存せず、外側は内側に依存する）") {
    val dependencies = LivingDocs.moduleDependencies(buildText).toMap
    assertEquals(dependencies.get("domain"), Some(Nil))
    assert(dependencies.get("application").exists(_.contains("domain")))
    assert(dependencies.get("adapter-http").exists(_.contains("application")))
    assert(dependencies.get("adapter-persistence").exists(_.contains("application")))
  }

  // ---- ガイドツアー ----

  LivingDocs.tourDocs.foreach { doc =>
    test(s"ツアー「${doc.title}」は、順位が一意で、${LivingDocs.MaxSteps} ステップ以内で、文書と一致する") {
      val ofTour = LivingDocs.steps.filter(_.tour == doc.tour)
      assert(ofTour.nonEmpty, "ステップが無い")
      assert(ofTour.size <= LivingDocs.MaxSteps, s"ステップが ${ofTour.size} 個ある")
      assertEquals(ofTour.map(_.rank).distinct.size, ofTour.size, "順位が重複している")
      check(
        doc.file,
        LivingDocs.tourMarkdown(doc, LivingDocs.steps, events, openApi),
        LivingDocs.tourFrontMatter(doc)
      )
    }
  }

  test("すべての @tour は、定義したツアーのどれかに属する") {
    val known = LivingDocs.tourDocs.map(_.tour).toSet
    LivingDocs.steps.foreach(s =>
      assert(known.contains(s.tour), s"${s.element} のツアー「${s.tour}」が未定義")
    )
  }
