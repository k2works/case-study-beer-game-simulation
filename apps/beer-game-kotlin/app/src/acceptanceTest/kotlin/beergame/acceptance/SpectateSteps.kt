package beergame.acceptance

import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val HTTP_UNPROCESSABLE = 422
private const val ALL_ROLES_LIVE = "ALL_ROLES_LIVE"
private const val RESTORE_INVENTORY = "RESTORE_INVENTORY"

/** 体験の立場（D12 案 A）から、要求の役割の値へ。 */
private val SPECTATE_PERSPECTIVES = mapOf("小売業者" to "RETAILER", "卸売業者" to "WHOLESALER", "ビール工場" to "FACTORY")

/** 観戦の公開範囲の表示名から、要求の値へ。 */
private val SPECTATE_DISCLOSURES = mapOf("全立場を見せる" to ALL_ROLES_LIVE, "チーム合計のみ" to "TEAM_TOTAL")

/**
 * 観戦（US7.4。B19）のステップ定義。観戦は既存の観察（`GET /games/{id}/observation`）を広げたもの。
 * 部屋の作成・参加・保存は、みんなで体験（[TogetherExperienceSteps]）と同じ API を使う。薄く保つ。
 */
class SpectateSteps {
    private val ctx get() = Scenario.current
    private var spectatorCookie: String? = null
    private var previousVersions: JsonObject? = null

    private fun spectator(): String = checkNotNull(spectatorCookie) { "観戦者が参加していない" }

    private fun roomStarted(disclosure: String) {
        val created = ctx.createRoom(RESTORE_INVENTORY, disclosure)
        expect(created.status == ScenarioContext.HTTP_CREATED) { "部屋を作れない: ${created.status} ${created.text}" }
        listOf("A" to "小売業者", "B" to "卸売業者").forEach { (name, perspective) ->
            val joined = ctx.join(ctx.game, name)
            val role = checkNotNull(SPECTATE_PERSPECTIVES[perspective])
            val chosen = ctx.api.chooseRole(ctx.game.id, role, joined.cookie)
            expect(chosen.status == ScenarioContext.HTTP_OK) { "立場を選べない: ${chosen.status} ${chosen.text}" }
            joined.role = Role.ofApi(role)
        }
        val started = ctx.start(ctx.game)
        expect(started.status == ScenarioContext.HTTP_OK) { "部屋を開始できない: ${started.status} ${started.text}" }
    }

    private fun observation(): JsonObject {
        val response = ctx.response()
        expect(response.status == ScenarioContext.HTTP_OK) { "観戦の画面を開けない: ${response.status} ${response.text}" }
        return response.json
    }

    private fun roles(): List<JsonObject> = observation().array("roles").map { it.jsonObject }

    // ---- 部屋と観戦者 ----

    // 公開範囲を選ばない部屋（「小売業者に「A」、卸売業者に「B」が参加した部屋が、開始されている」）は、みんなで体験のステップが作る。
    @Given("小売業者に「A」、卸売業者に「B」が参加した、全立場を見せる部屋が、開始されている")
    fun liveRoomStarted() = roomStarted(ALL_ROLES_LIVE)

    @Given("観戦者が、観戦用の招待コードで参加している")
    fun spectatorJoined() {
        val joined = ctx.api.observe(checkNotNull(ctx.invitationCode) { "観戦用の招待コードが無い" }, "観戦者")
        expect(joined.status == ScenarioContext.HTTP_OK) { "観戦者として参加できない: ${joined.status} ${joined.text}" }
        spectatorCookie = checkNotNull(joined.credential()) { "観戦者の資格が発行されていない" }
    }

    // ---- 観戦の画面を開く ----

    @When("観戦者が、観戦の画面を開く")
    fun spectatorOpens() {
        ctx.last = ctx.api.observation(ctx.game.id, spectator())
    }

    @Given("観戦者が、観戦の画面を開いている")
    fun spectatorOpened() {
        spectatorOpens()
        previousVersions = observation().obj("versions")
    }

    /** 体験の振り返り（US7.5。B20）。観戦者も、終了後は振り返りを見られる。 */
    @When("観戦者が振り返りを取得する")
    fun spectatorFetchesReview() {
        ctx.last = ctx.api.review(ctx.game.id, spectator())
    }

    @When("作成者が、観戦の画面を開く")
    fun facilitatorOpens() {
        ctx.last = ctx.api.observation(ctx.game.id, ctx.game.facilitator)
    }

    @When("参加者「{}」が、観戦の画面を開こうとする")
    fun participantTriesToOpen(name: String) {
        ctx.last = ctx.api.observation(ctx.game.id, ctx.game.participantNamed(name).cookie)
    }

    // ---- 役割別の値と推移（AC7.4.1） ----

    @Then("観戦の画面に、4 つの役割の在庫・受注残・発注が並ぶ")
    fun fourRolesShown() {
        val roles = roles()
        expect(roles.map { it.text("role") } == Role.entries.map { it.apiName }) { "4 つの役割が順に並んでいない: $roles" }
        expect(roles.all { "inventory" in it && "backlog" in it && "lastOrder" in it }) { "在庫・受注残・発注が無い: $roles" }
    }

    @Then("観戦の画面で、自動の役割は一次卸と工場である")
    fun autoRolesShown() {
        val auto = roles().filter { it["auto"]?.jsonPrimitive?.content == "true" }.map { it.text("role") }
        expect(auto == listOf("DISTRIBUTOR", "FACTORY")) { "自動の役割が違う: $auto" }
    }

    @Then("観戦の画面の第 {int} 週の発注の推移は、小売店 {int}、二次卸 {int} である")
    fun historyOfWeek(
        week: Int,
        retailer: Int,
        wholesaler: Int,
    ) {
        val orders =
            observation()
                .array("history")
                .map { it.jsonObject }
                .filter { it.number("week") == week }
                .associate { it.text("role") to it.number("order") }
        expect(orders.size == Role.entries.size) { "第 $week 週の推移が 4 役割分ではない: $orders" }
        expect(orders["RETAILER"] == retailer && orders["WHOLESALER"] == wholesaler) { "発注の推移が違う: $orders" }
    }

    @Then("観戦の画面の入力済みの立場は「{}」だけである")
    fun submittedRoles(perspective: String) {
        val submitted = observation().array("submittedRoles").map { it.jsonPrimitive.content }
        expect(submitted == listOf(checkNotNull(SPECTATE_PERSPECTIVES[perspective]))) { "入力済みの立場が違う: $submitted" }
    }

    @Then("観戦の画面に、確定していない週の発注の値は含まれない")
    fun noPendingDecision() {
        val body = observation()
        expect(body.array("history").isEmpty()) { "確定していない週の推移が含まれている: $body" }
        expect(roles().none { "lastOrder" in it }) { "確定していない週の発注が含まれている: $body" }
    }

    // ---- 反映（AC7.4.2） ----

    @Then("観戦の画面を開き直すと、現在週は第 {int} 週で、版は前より進んでいる")
    fun reopenedAtWeek(week: Int) {
        spectatorOpens()
        val body = observation()
        expect(body.number("week") == week) { "現在週が第 $week 週ではない: $body" }
        val before = checkNotNull(previousVersions) { "前の版を控えていない" }
        expect(body.obj("versions").number("session") > before.number("session")) {
            "版が進んでいない: ${body.obj("versions")} / $before"
        }
    }

    // ---- チーム合計のみ（AC7.4.3）と公開範囲（AC7.4.5） ----

    @Then("観戦の画面の公開範囲は「{}」で、第 {int} 週のチーム合計が含まれる")
    fun teamTotalOnly(
        policy: String,
        week: Int,
    ) {
        val totals = observation().obj("totals")
        expect(totals.text("policy") == policy) { "公開範囲が $policy ではない: $totals" }
        expect(totals.array("weeks").any { it.jsonObject.number("week") == week }) { "第 $week 週の合計が無い: $totals" }
    }

    @Then("観戦の画面に、役割別の値と注文の推移は含まれない")
    fun noLiveValues() {
        val body = observation()
        val leaked = listOf("roles", "history", "submittedRoles").filter { it in body }
        expect(leaked.isEmpty()) { "役割別の値が含まれている: $leaked" }
    }

    @Then("観戦の画面の公開範囲は「{}」である")
    fun policyIs(policy: String) {
        val totals = observation().obj("totals")
        expect(totals.text("policy") == policy) { "公開範囲が $policy ではない: $totals" }
    }

    // ---- 需要と状態の変更（AC7.4.4） ----

    @Then("観戦の画面に、受けた注文と需要の項目は含まれない")
    fun noOrdersOrDemand() {
        val text = ctx.response().text
        val leaked = listOf("orders", "demand", "incomingOrder", "arrivals").filter { "\"$it\"" in text }
        expect(leaked.isEmpty()) { "受けた注文や需要の項目が含まれている: $leaked" }
    }

    @When("観戦者が、第 {int} 週の発注として {int} を保存しようとする")
    fun spectatorTriesToSave(
        week: Int,
        quantity: Int,
    ) {
        ctx.last = ctx.api.saveDecision(ctx.game.id, week, quantity.toString(), spectator())
    }

    // ---- 一人で体験（AC7.4.5） ----

    @When("体験者が、観戦の公開範囲「{}」を付けて、一人で体験を始めようとする")
    fun soloWithDisclosure(label: String) {
        val disclosure = checkNotNull(SPECTATE_DISCLOSURES[label]) { "知らない公開範囲: $label" }
        ctx.last = ctx.api.createExperience("RETAILER", RESTORE_INVENTORY, disclosure)
    }

    @Then("入力の誤りとして拒否される")
    fun validationRejected() {
        val response = ctx.response()
        expect(response.status == HTTP_UNPROCESSABLE && "disclosure" in response.text) {
            "公開範囲の入力の誤りとして拒否されていない: ${response.status} ${response.text}"
        }
    }
}
