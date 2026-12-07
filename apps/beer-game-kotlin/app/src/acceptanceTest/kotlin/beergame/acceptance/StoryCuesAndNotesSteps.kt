package beergame.acceptance

import io.cucumber.datatable.DataTable
import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

private const val HTTP_UNPROCESSABLE = 422
private const val STORY_CUE = "storyCue"
private const val NOTES_TABLE = "decision_notes"

/** 体験の立場（D12 案 A）から、要求の役割の値へ。 */
private val CUE_PERSPECTIVES = mapOf("小売業者" to "RETAILER", "卸売業者" to "WHOLESALER", "ビール工場" to "FACTORY")

/** ほかの立場の進め方（自動プレイヤーの方針）。 */
private val CUE_POLICIES = mapOf("中継" to "PASS_THROUGH", "在庫を戻す" to "RESTORE_INVENTORY")

/**
 * 物語の手がかりと判断メモ（US7.3。B21）のステップ定義。手がかりは参加者のプレイの状態（`GET /sessions/{id}/state`）の
 * 任意の `storyCue`、判断メモは発注の保存の本文の任意の `note`。振り返りの判断メモ（AC7.5.4）もここに置く。薄く保つ。
 */
class StoryCuesAndNotesSteps {
    private val ctx get() = Scenario.current

    private fun player(): Participant = ctx.game.participants.single()

    private fun state(): JsonObject {
        val response = ctx.response()
        expect(response.status == ScenarioContext.HTTP_OK) { "プレイの状態を取得できない: ${response.status} ${response.text}" }
        return response.json
    }

    private fun note(length: Int): String = "考".repeat(length)

    private fun saveWithNote(
        cookie: String,
        week: Int,
        quantity: Int,
        note: String,
    ) = ctx.api.saveDecisionWithNote(ctx.game.id, week, quantity, JsonPrimitive(note).toString(), cookie)

    private fun saved(response: ApiResponse) {
        ctx.last = response
        expect(response.status == ScenarioContext.HTTP_OK) { "保存できない: ${response.status} ${response.text}" }
    }

    // ---- 手がかり ----

    @Given("体験者が、手がかりを表示しない設定で、立場「{}」、ほかの立場の進め方「{}」で、一人で体験を始めている")
    fun startedWithoutCues(
        perspective: String,
        policy: String,
    ) {
        val response =
            ctx.createExperience(
                checkNotNull(CUE_PERSPECTIVES[perspective]) { "知らない立場: $perspective" },
                checkNotNull(CUE_POLICIES[policy]) { "知らない進め方: $policy" },
                storyCues = false,
            )
        expect(response.status == ScenarioContext.HTTP_CREATED) { "体験を始められない: ${response.status} ${response.text}" }
    }

    @When("体験者が、自分のプレイの状態を取得する")
    fun playerFetchesState() {
        ctx.last = ctx.sessionState(ctx.game, player().cookie)
    }

    @When("参加者「{}」が、自分のプレイの状態を取得する")
    fun participantFetchesState(name: String) {
        ctx.last = ctx.sessionState(ctx.game, ctx.game.participantNamed(name).cookie)
    }

    @Then("手がかり「{}」が示される")
    fun cueShown(id: String) {
        val cue = state()[STORY_CUE]?.jsonObject
        expect(cue?.text("id") == id) { "手がかり $id が示されていない: ${ctx.response().text}" }
    }

    @Then("手がかりは示されない")
    fun noCue() {
        expect(STORY_CUE !in state()) { "手がかりが示されている: ${ctx.response().text}" }
    }

    @Then("手がかりは識別子だけで、数量を含まない")
    fun cueHasOnlyId() {
        val cue = state().obj(STORY_CUE)
        // 文の正本は画面の定数で、API は識別子だけを返す（数量を運ぶ項目を持たない）
        expect(cue.keys == setOf("id")) {
            "手がかりに識別子以外の項目がある: $cue"
        }
    }

    @Then("観戦の画面と、作成者のプレイの状態に、手がかりは含まれない")
    fun noCueForOthers() {
        val spectator = ctx.api.observation(ctx.game.id, checkNotNull(ctx.spectator) { "観戦者が参加していない" })
        val facilitator = ctx.sessionState(ctx.game)
        listOf("観戦の画面" to spectator, "作成者のプレイの状態" to facilitator).forEach { (label, response) ->
            expect(response.status == ScenarioContext.HTTP_OK) { "$label を取得できない: ${response.status} ${response.text}" }
            expect(STORY_CUE !in response.text) { "$label に手がかりが含まれている: ${response.text}" }
        }
    }

    // ---- 判断メモの保存 ----

    @When("体験者が、第 {int} 週の発注として {int} を、判断メモ「{}」を付けて保存する")
    fun playerSavesWithNote(
        week: Int,
        quantity: Int,
        note: String,
    ) = saved(saveWithNote(player().cookie, week, quantity, note))

    @When("参加者「{}」が、第 {int} 週の発注として {int} を、判断メモ「{}」を付けて保存する")
    fun participantSavesWithNote(
        name: String,
        week: Int,
        quantity: Int,
        note: String,
    ) = saved(saveWithNote(ctx.game.participantNamed(name).cookie, week, quantity, note))

    @When("体験者が、第 {int} 週の発注として {int} を、{int} 文字の判断メモを付けて保存しようとする")
    fun playerTriesLongNote(
        week: Int,
        quantity: Int,
        length: Int,
    ) {
        ctx.last = saveWithNote(player().cookie, week, quantity, note(length))
    }

    @When("体験者が、第 {int} 週の発注として {int} を、{int} 文字の判断メモを付けて保存する")
    fun playerSavesNoteOfLength(
        week: Int,
        quantity: Int,
        length: Int,
    ) = saved(saveWithNote(player().cookie, week, quantity, note(length)))

    @When("小売店の参加者が、第 {int} 週の発注として {int} を、判断メモ「{}」を付けて保存しようとする")
    fun retailerTriesNote(
        week: Int,
        quantity: Int,
        note: String,
    ) {
        ctx.last = saveWithNote(ctx.game.playerOf(Role.RETAILER).cookie, week, quantity, note)
    }

    @Then("入力の誤りとして拒否され、誤りの対象は「{}」である")
    fun rejectedOnField(field: String) {
        val response = ctx.response()
        val fields =
            if ("errors" in
                response.json
            ) {
                response.json.array("errors").map { it.jsonObject.text("field") }
            } else {
                emptyList()
            }
        expect(response.status == HTTP_UNPROCESSABLE && field in fields) {
            "「$field」の入力の誤りとして拒否されていない: ${response.status} ${response.text}"
        }
    }

    @Then("観戦の画面、参加者「{}」と作成者のプレイの状態、作成者のロビーのどれにも、「{}」は含まれない")
    fun noteHiddenFromOthers(
        other: String,
        note: String,
    ) {
        val responses =
            listOf(
                "観戦の画面" to ctx.api.observation(ctx.game.id, checkNotNull(ctx.spectator) { "観戦者が参加していない" }),
                "参加者「$other」のプレイの状態" to ctx.sessionState(ctx.game, ctx.game.participantNamed(other).cookie),
                "作成者のプレイの状態" to ctx.sessionState(ctx.game),
                "作成者のロビー" to ctx.api.lobby(ctx.game.id, ctx.game.facilitator),
            )
        responses.forEach { (label, response) ->
            expect(response.status == ScenarioContext.HTTP_OK) { "$label を取得できない: ${response.status} ${response.text}" }
            expect(note !in response.text) { "$label に判断メモが含まれている: ${response.text}" }
        }
    }

    // ---- 振り返りの判断メモ（AC7.5.4）----

    private fun reviewNotes(): List<JsonObject> {
        val response = ctx.response()
        expect(response.status == ScenarioContext.HTTP_OK) { "振り返りを取得できない: ${response.status} ${response.text}" }
        return response.json
            .obj("experience")
            .array("notes")
            .map { it.jsonObject }
    }

    @Then("振り返りの判断メモは、週の順に次のとおりである")
    fun reviewNotesAre(table: DataTable) {
        val expected =
            table.asMaps().map { row ->
                val cell = { name: String -> checkNotNull(row[name]) { "表に「$name」が無い" } }
                Triple(Role.ofLabel(cell("立場")).apiName, cell("週").toInt(), cell("メモ"))
            }
        val actual = reviewNotes().map { Triple(it.text("role"), it.number("week"), it.text("note")) }
        expect(actual == expected) { "振り返りの判断メモが違う: $actual（期待: $expected）" }
    }

    @Then("振り返りの判断メモは空である")
    fun reviewNotesEmpty() {
        expect(reviewNotes().isEmpty()) { "振り返りに判断メモがある: ${ctx.response().text}" }
    }

    // ---- 保持期限後の削除（AC7.3.5）----

    @Given("判断メモの表に、このゲームの行が {int} 件ある")
    fun noteRows(count: Int) {
        val actual = ctx.app.rowsByTable(ctx.game.id)[NOTES_TABLE]
        expect(actual == count) { "判断メモの表の行が $count 件でない: $actual" }
    }

    @Then("判断メモの表に、このゲームの行が残らない")
    fun noNoteRows() = noteRows(0)
}
