package beergame.acceptance

import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val HTTP_UNPROCESSABLE = 422

/** 体験の立場（D12 案 A）。一次卸は選べないことを確かめるために、要求の値としてだけ持つ。 */
private val PERSPECTIVES =
    mapOf("小売業者" to "RETAILER", "卸売業者" to "WHOLESALER", "ビール工場" to "FACTORY", "一次卸" to "DISTRIBUTOR")

/** ほかの立場の進め方（自動プレイヤーの方針）。 */
private val POLICIES = mapOf("中継" to "PASS_THROUGH", "在庫を戻す" to "RESTORE_INVENTORY")

/** 結果の比較に使う項目（発注・在庫・受注残・費用）。 */
private val COMPARED = listOf("role", "week", "order", "inventory", "backlog", "cost", "cumulativeCost")

/** 一人で体験（US7.1）のステップ定義。体験は HTTP の `POST /experiences` で始め、確定は自動確定に任せる。薄く保つ。 */
class ExperienceSteps {
    private val ctx get() = Scenario.current

    private fun perspective(label: String) = checkNotNull(PERSPECTIVES[label]) { "知らない立場: $label" }

    private fun policy(label: String) = checkNotNull(POLICIES[label]) { "知らない進め方: $label" }

    private fun begin(
        perspective: String,
        policy: String,
    ): ApiResponse {
        val response = ctx.createExperience(perspective(perspective), policy(policy))
        expect(response.status == ScenarioContext.HTTP_CREATED) { "体験を始められない: ${response.status} ${response.text}" }
        return response
    }

    private fun player(game: GameContext = ctx.game): Participant = game.participants.single()

    private fun gameState(game: GameContext = ctx.game): JsonObject = ctx.api.gameState(game.id, game.facilitator).json

    private fun sessionState(game: GameContext = ctx.game): JsonObject = ctx.sessionState(game).json

    private fun results(game: GameContext = ctx.game): List<JsonObject> =
        sessionState(game).array("results").map { it.jsonObject }

    private fun saveWeeks(
        game: GameContext,
        quantities: List<Int>,
        firstWeek: Int = 1,
    ) {
        quantities.forEachIndexed { index, quantity ->
            val week = firstWeek + index
            val saved = ctx.api.saveDecision(game.id, week, quantity.toString(), player(game).cookie)
            expect(saved.status == ScenarioContext.HTTP_OK) { "第 $week 週を保存できない: ${saved.status} ${saved.text}" }
        }
    }

    // ---- 始める ----

    @When("体験者が、立場「{}」、ほかの立場の進め方「{}」で、一人で体験を始める")
    fun start(
        perspective: String,
        policy: String,
    ) {
        ctx.last = ctx.createExperience(perspective(perspective), policy(policy))
    }

    @Given("体験者が、立場「{}」、ほかの立場の進め方「{}」で、一人で体験を始めている")
    fun started(
        perspective: String,
        policy: String,
    ) {
        begin(perspective, policy)
    }

    @Given("体験者 A と体験者 B が、それぞれ、立場「{}」、ほかの立場の進め方「{}」で、一人で体験を始めている")
    fun twoStarted(
        perspective: String,
        policy: String,
    ) {
        repeat(2) { begin(perspective, policy) }
    }

    @When("体験者が、立場「{}」で、一人で体験を始めようとする")
    fun tryStart(perspective: String) {
        ctx.last = ctx.createExperience(perspective(perspective), policy("在庫を戻す"))
    }

    // ---- 作られたゲーム ----

    @Then("体験のゲームが作られ、進行中である")
    fun createdAndRunning() {
        val response = ctx.response()
        expect(response.status == ScenarioContext.HTTP_CREATED) { "作られていない: ${response.status} ${response.text}" }
        expect(gameState().text("status") == "STARTED") { "進行中ではない: ${gameState()}" }
    }

    @Then("現在の週は第 {int} 週である")
    fun currentWeek(week: Int) {
        val actual = sessionState().number("week")
        expect(actual == week) { "現在の週は第 $week 週のはずが、第 $actual 週" }
    }

    @Then("ゲームの最終週は {int} である")
    fun finalWeek(week: Int) {
        val actual = gameState().number("finalWeek")
        expect(actual == week) { "最終週が $week ではない: $actual" }
    }

    /** 将来の週の需要は API に出さない（開示の規則）ので、作成の事実（保存先）から読む。 */
    @Then("ゲームの需要系列は、第 1 週が {int} で、第 2 週から第 {int} 週までが {int} である")
    fun demandSeries(
        first: Int,
        last: Int,
        rest: Int,
    ) {
        val created = ctx.app.auditTrail(ctx.game.id).first { it.eventType == "GameCreated" }
        val demand =
            Json
                .parseToJsonElement(created.payload)
                .jsonObject
                .obj("settings")
                .array("demand")
                .map { it.jsonPrimitive.int }
        expect(demand == listOf(first) + List(last - 1) { rest }) { "需要系列が違う: $demand" }
    }

    @Then("4 役割の在庫は、それぞれ {int} である")
    fun inventories(units: Int) {
        val roles = sessionState().obj("roles")
        val actual = Role.entries.associateWith { roles.obj(it.apiName).number("inventory") }
        expect(actual.values.all { it == units }) { "在庫が $units ではない: $actual" }
    }

    // ---- 立場と自動プレイヤー ----

    @Then("作成者は「{}」の参加者として割り当てられている")
    fun playerAssigned(label: String) {
        val role = Role.ofLabel(label)
        val state = ctx.api.gameState(ctx.game.id, player().cookie).json
        expect(state.text("role") == role.apiName) { "体験者の役割が ${role.apiName} ではない: $state" }
    }

    @Then("「{}」以外の 3 役割は、自動プレイヤーが担っている")
    fun othersAreAuto(label: String) {
        val role = Role.ofLabel(label)
        val auto = gameState().obj("autoRoles").keys
        expect(
            auto ==
                Role.entries
                    .filter { it != role }
                    .map { it.apiName }
                    .toSet(),
        ) { "自動の役割が違う: $auto" }
    }

    @Then("一次卸の自動プレイヤーの方針は「{}」である")
    fun distributorPolicy(label: String) = policiesAre(listOf(Role.DISTRIBUTOR), label)

    @Then("二次卸と工場の自動プレイヤーの方針は「{}」である")
    fun wholesalerAndFactoryPolicy(label: String) = policiesAre(listOf(Role.WHOLESALER, Role.FACTORY), label)

    private fun policiesAre(
        roles: List<Role>,
        label: String,
    ) {
        val auto = gameState().obj("autoRoles")
        roles.forEach { role ->
            val actual = auto[role.apiName]?.jsonPrimitive?.content
            expect(actual == policy(label)) { "${role.label}の方針が ${policy(label)} ではない: $actual" }
        }
    }

    // ---- 拒否 ----

    @Then("体験のゲームは作られない")
    fun notCreated() {
        val response = ctx.response()
        expect(response.status == HTTP_UNPROCESSABLE && ctx.games.isEmpty()) {
            "拒否されていない: ${response.status} ${response.text}"
        }
    }

    @Then("誤りの対象は「perspective」であり、小売業者・卸売業者・ビール工場から選ぶという修正内容が示される")
    fun perspectiveErrorShown() {
        val error =
            ctx
                .response()
                .json
                .array("errors")
                .map { it.jsonObject }
                .firstOrNull { it.text("field") == "perspective" }
        val message = error?.text("message").orEmpty()
        expect(listOf("小売業者", "卸売業者", "ビール工場").all { it in message }) {
            "perspective の修正内容が示されていない: ${ctx.response().text}"
        }
    }

    @When("進行役が、自動確定を無効にしようとする")
    fun facilitatorTriesToDisable() {
        ctx.last = ctx.api.setCommitMode(ctx.game.id, "MANUAL", ctx.game.facilitator)
    }

    @Then("体験のゲームは自動確定が必要だという理由で拒否される")
    fun rejectedBecauseAutoCommitRequired() {
        val response = ctx.response()
        expect(
            response.status == HTTP_UNPROCESSABLE &&
                response.json.text("code") == "session.scenario_requires_auto_commit",
        ) {
            "自動確定が必要だという理由で拒否されていない: ${response.status} ${response.text}"
        }
    }

    // ---- 進める ----

    @When("体験者が、第 {int} 週の発注として {int} を保存する")
    fun saveOne(
        week: Int,
        quantity: Int,
    ) = saveWeeks(ctx.game, listOf(quantity), week)

    @When("体験者が、第 {int} 週から第 {int} 週まで、毎週の発注として {int} を保存する")
    fun saveEvery(
        first: Int,
        last: Int,
        quantity: Int,
    ) = saveWeeks(ctx.game, List(last - first + 1) { quantity }, first)

    @When("2 人が、第 {int} 週から第 {int} 週まで、毎週の発注として {} を保存する")
    fun bothSave(
        first: Int,
        last: Int,
        series: String,
    ) {
        val quantities = series.split("、").map { it.trim().toInt() }
        expect(quantities.size == last - first + 1) { "週の数と発注の数が違う: $series" }
        ctx.games.forEach { saveWeeks(it, quantities, first) }
    }

    @Then("第 {int} 週の発注は、小売店 {int}、二次卸 {int}、一次卸 {int}、工場 {int} である")
    fun ordersOfWeek(
        week: Int,
        retailer: Int,
        wholesaler: Int,
        distributor: Int,
        factory: Int,
    ) {
        val expected =
            mapOf(
                "RETAILER" to retailer,
                "WHOLESALER" to wholesaler,
                "DISTRIBUTOR" to distributor,
                "FACTORY" to factory,
            )
        val actual = results().filter { it.number("week") == week }.associate { it.text("role") to it.number("order") }
        expect(actual == expected) { "第 $week 週の発注が違う: $actual" }
    }

    @Then("2 つのゲームの第 {int} 週から第 {int} 週までの、4 役割の発注・在庫・受注残・費用は一致する")
    fun bothExperiencesMatch(
        first: Int,
        last: Int,
    ) {
        val compared =
            ctx.games.map { game ->
                results(game)
                    .filter { it.number("week") in first..last }
                    .map { result -> COMPARED.map { result.getValue(it).toString() } }
            }
        expect(compared.size == 2) { "体験が 2 つではない: ${compared.size}" }
        expect(compared[0].size == (last - first + 1) * Role.entries.size) { "結果の件数が違う: ${compared[0].size}" }
        expect(compared[0] == compared[1]) { "2 つの体験の結果が一致しない:\n${compared[0]}\n${compared[1]}" }
    }

    // ---- 表示と出力 ----

    @Then("ゲームの設定の種別は「体験シナリオ」で、シナリオは「ラバーズ・ビール」である")
    fun settingsKindIsScenario() {
        val state = gameState()
        expect(state.text("settingsKind") == "SCENARIO" && state.text("scenario") == "LOVERS_BEER") {
            "体験シナリオ（ラバーズ・ビール）ではない: $state"
        }
    }

    @Then("ゲームは終了している")
    fun ended() {
        expect(gameState().text("status") == "ENDED") { "ゲームが終了していない: ${gameState()}" }
    }

    @Then("JSON の出力の設定の種別は「体験シナリオ」で、シナリオは「ラバーズ・ビール」である")
    fun exportRecordsScenario() {
        val export = ctx.api.export(ctx.game.id, "json", ctx.game.facilitator)
        expect(export.status == ScenarioContext.HTTP_OK) { "出力できない: ${export.status} ${export.text}" }
        val settings = export.json.obj("settings")
        expect(settings.text("kind") == "SCENARIO" && settings.text("scenario") == "LOVERS_BEER") {
            "出力に体験シナリオ（ラバーズ・ビール）が記録されていない: $settings"
        }
    }
}
