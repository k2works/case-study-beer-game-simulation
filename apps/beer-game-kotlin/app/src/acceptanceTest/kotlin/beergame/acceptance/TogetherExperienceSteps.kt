package beergame.acceptance

import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val HTTP_UNPROCESSABLE = 422

/** 体験の立場（D12 案 A）。一次卸は選べないことを確かめるために、要求の値としてだけ持つ。 */
private val TOGETHER_PERSPECTIVES =
    mapOf("小売業者" to "RETAILER", "卸売業者" to "WHOLESALER", "ビール工場" to "FACTORY", "一次卸" to "DISTRIBUTOR")

/** ほかの立場の進め方（自動プレイヤーの方針）。 */
private val TOGETHER_POLICIES = mapOf("中継" to "PASS_THROUGH", "在庫を戻す" to "RESTORE_INVENTORY")

/** みんなで体験（US7.2）のステップ定義。部屋は `POST /experiences`（mode=TOGETHER）で作り、参加者は自分で立場を選ぶ。薄く保つ。 */
class TogetherExperienceSteps {
    private val ctx get() = Scenario.current

    private fun perspective(label: String) = checkNotNull(TOGETHER_PERSPECTIVES[label]) { "知らない立場: $label" }

    private fun policy(label: String) = checkNotNull(TOGETHER_POLICIES[label]) { "知らない進め方: $label" }

    private fun roleOf(perspective: String): Role = Role.ofApi(perspective(perspective))

    private fun participant(name: String): Participant = ctx.game.participantNamed(name)

    private fun gameState(): JsonObject = ctx.api.gameState(ctx.game.id, ctx.game.facilitator).json

    private fun autoRoles(): Map<String, String> =
        gameState()["autoRoles"]?.jsonObject?.mapValues { it.value.jsonPrimitive.content }.orEmpty()

    private fun participantState(name: String): ApiResponse {
        val state = ctx.api.sessionState(ctx.game.id, participant(name).cookie)
        expect(state.status == ScenarioContext.HTTP_OK) { "状態を取得できない: ${state.status} ${state.text}" }
        return state
    }

    private fun room(policy: String) {
        val response = ctx.createRoom(policy(policy))
        expect(response.status == ScenarioContext.HTTP_CREATED) { "部屋を作れない: ${response.status} ${response.text}" }
    }

    private fun joinAndChoose(
        name: String,
        perspective: String,
    ): ApiResponse {
        val joined = ctx.join(ctx.game, name)
        val response = ctx.api.chooseRole(ctx.game.id, perspective(perspective), joined.cookie)
        if (response.status == ScenarioContext.HTTP_OK) joined.role = roleOf(perspective)
        return response
    }

    private fun startRoom() {
        val started = ctx.start(ctx.game)
        expect(started.status == ScenarioContext.HTTP_OK) { "部屋を開始できない: ${started.status} ${started.text}" }
    }

    private fun save(
        name: String,
        week: Int,
        quantity: Int,
    ): ApiResponse = ctx.api.saveDecision(ctx.game.id, week, quantity.toString(), participant(name).cookie)

    private fun switchToAuto(
        perspective: String,
        cookie: String,
    ): ApiResponse = ctx.api.switchRoleToAuto(ctx.game.id, roleOf(perspective), cookie)

    // ---- 部屋を作る ----

    @When("作成者が、ほかの立場の進め方「{}」で、みんなで体験する部屋を作る")
    fun createRoom(policy: String) {
        ctx.last = ctx.createRoom(policy(policy))
    }

    @Given("作成者が、ほかの立場の進め方「{}」で、みんなで体験する部屋を作っている")
    fun roomCreated(policy: String) = room(policy)

    @Then("体験のゲームが準備中で作られ、参加コードと観戦用の招待コードが示される")
    fun roomIsPreparing() {
        val response = ctx.response()
        expect(response.status == ScenarioContext.HTTP_CREATED) { "作られていない: ${response.status} ${response.text}" }
        val state = gameState()
        expect(state.text("status") == "PREPARING" && state.text("settingsKind") == "SCENARIO") {
            "準備中の体験のゲームではない: $state"
        }
        expect(response.json.text("joinCode").isNotBlank()) { "参加コードが無い: ${response.text}" }
        expect(ctx.invitationCode.orEmpty().isNotBlank()) { "観戦用の招待コードが無い: ${response.text}" }
    }

    @Then("観戦用の招待コードで、観察者として参加できる")
    fun observerCanJoin() {
        val observed = ctx.api.observe(checkNotNull(ctx.invitationCode), "観戦者")
        expect(observed.status == ScenarioContext.HTTP_OK && observed.json.text("kind") == "OBSERVER") {
            "観察者として参加できない: ${observed.status} ${observed.text}"
        }
    }

    @Then("自動の役割は一次卸だけで、方針は「{}」である")
    fun onlyDistributorIsAuto(label: String) {
        expect(autoRoles() == mapOf("DISTRIBUTOR" to policy(label))) { "自動の役割が一次卸だけではない: ${autoRoles()}" }
    }

    @Then("自動の役割は、一次卸だけである")
    fun onlyDistributorRemainsAuto() {
        expect(autoRoles().keys == setOf("DISTRIBUTOR")) { "自動の役割が一次卸だけではない: ${autoRoles()}" }
    }

    // ---- 参加して立場を選ぶ ----

    @When("参加者「{}」が、参加コードで参加して、立場「{}」を選ぶ")
    fun joinAndChooseNow(
        name: String,
        perspective: String,
    ) {
        ctx.last = joinAndChoose(name, perspective)
    }

    @When("参加者「{}」が、参加コードで参加して、立場「{}」を選ぼうとする")
    fun tryJoinAndChoose(
        name: String,
        perspective: String,
    ) {
        ctx.last = joinAndChoose(name, perspective)
    }

    @Given("参加者「{}」が、参加コードで参加して、立場「{}」を選んでいる")
    fun joinedAndChosen(
        name: String,
        perspective: String,
    ) {
        val response = joinAndChoose(name, perspective)
        expect(response.status == ScenarioContext.HTTP_OK) { "立場を選べない: ${response.status} ${response.text}" }
    }

    @Given("小売業者に「{}」、卸売業者に「{}」が参加した部屋が、開始されている")
    fun twoPlayerRoomStarted(
        retailer: String,
        wholesaler: String,
    ) {
        room("在庫を戻す")
        joinedAndChosen(retailer, "小売業者")
        joinedAndChosen(wholesaler, "卸売業者")
        startRoom()
    }

    @Then("参加者「{}」は「{}」の参加者として割り当てられている")
    fun participantAssigned(
        name: String,
        label: String,
    ) {
        val state = ctx.api.gameState(ctx.game.id, participant(name).cookie).json
        expect(state.text("role") == Role.ofLabel(label).apiName) { "参加者「$name」の役割が $label ではない: $state" }
    }

    @Then("一次卸は体験で選べないという理由で拒否される")
    fun distributorNotPlayable() {
        val response = ctx.response()
        expect(response.status == HTTP_UNPROCESSABLE && response.code() == "game.role_not_playable_in_scenario") {
            "一次卸を選べないという拒否ではない: ${response.status} ${response.text}"
        }
    }

    // ---- 開始 ----

    @When("作成者が、部屋を開始する")
    fun start() {
        ctx.last = ctx.start(ctx.game)
    }

    @When("作成者が、部屋を開始しようとする")
    fun tryStart() = start()

    @Given("作成者が、部屋を開始している")
    fun started() = startRoom()

    @Then("体験のゲームは進行中である")
    fun running() {
        expect(gameState().text("status") == "STARTED") { "進行中ではない: ${gameState()}" }
    }

    @Then("体験のゲームは準備中のままである")
    fun stillPreparing() {
        expect(gameState().text("status") == "PREPARING") { "準備中ではない: ${gameState()}" }
    }

    @Then("自動の役割は、一次卸が「{}」、工場が「{}」である")
    fun distributorAndFactoryAuto(
        distributor: String,
        factory: String,
    ) {
        val expected = mapOf("DISTRIBUTOR" to policy(distributor), "FACTORY" to policy(factory))
        expect(autoRoles() == expected) { "自動の役割が違う: ${autoRoles()}" }
    }

    @Then("人の立場が 1 つも無いという理由で拒否される")
    fun noHumanRole() {
        val response = ctx.response()
        expect(response.status == HTTP_UNPROCESSABLE && response.code() == "game.no_human_role_in_experience") {
            "人の立場が無いという拒否ではない: ${response.status} ${response.text}"
        }
    }

    // ---- 待っている立場と開示 ----

    @When("参加者「{}」が、第 {int} 週の発注として {int} を保存する")
    fun saveNow(
        name: String,
        week: Int,
        quantity: Int,
    ) {
        val saved = save(name, week, quantity)
        expect(saved.status == ScenarioContext.HTTP_OK) { "保存できない: ${saved.status} ${saved.text}" }
        ctx.last = saved
    }

    @Given("参加者「{}」が、第 {int} 週の発注として {int} を保存している")
    fun saved(
        name: String,
        week: Int,
        quantity: Int,
    ) = saveNow(name, week, quantity)

    @When("参加者「{}」が、第 {int} 週の発注として {int} を保存しようとする")
    fun trySave(
        name: String,
        week: Int,
        quantity: Int,
    ) {
        ctx.last = save(name, week, quantity)
    }

    @When("参加者「{}」が、第 {int} 週から第 {int} 週まで、毎週の発注として {int} を保存する")
    fun saveEvery(
        name: String,
        first: Int,
        last: Int,
        quantity: Int,
    ) = (first..last).forEach { saveNow(name, it, quantity) }

    @Then("参加者「{}」に示される待っている立場は「{}」だけである")
    fun waitingRoles(
        name: String,
        perspective: String,
    ) {
        val waiting = participantState(name).json.array("waitingRoles").map { it.jsonPrimitive.content }
        expect(waiting == listOf(perspective(perspective))) { "待っている立場が違う: $waiting" }
    }

    @Then("参加者「{}」に示される状態には、卸売業者の発注の値が含まれない")
    fun noWholesalerOrderShown(name: String) {
        val state = participantState(name).json
        expect("roles" !in state && "results" !in state) { "他の立場の値が含まれている: $state" }
    }

    @Then("第 {int} 週の結果は 1 回分だけで、発注は小売店 {int}、二次卸 {int} である")
    fun firstWeekResult(
        week: Int,
        retailer: Int,
        wholesaler: Int,
    ) {
        val results =
            ctx
                .sessionState(ctx.game)
                .json
                .array("results")
                .map { it.jsonObject }
                .filter { it.number("week") == week }
        expect(results.size == Role.entries.size) { "第 $week 週の結果が 1 回分ではない: ${results.size}" }
        val orders = results.associate { it.text("role") to it.number("order") }
        expect(orders["RETAILER"] == retailer && orders["WHOLESALER"] == wholesaler) { "発注が違う: $orders" }
    }

    @When("参加者「{}」が、状態を取得する")
    fun fetchState(name: String) {
        ctx.last = participantState(name)
    }

    @Then("状態の役割別の値は、小売店の分だけである")
    fun onlyOwnRole() {
        val state = ctx.response().json
        expect(state.text("role") == "RETAILER" && "roleStatus" in state && "roles" !in state) {
            "自分の立場の値だけではない: $state"
        }
    }

    @Then("状態には、卸売業者が保存した発注の値が含まれない")
    fun wholesalerValueHidden() {
        val state = ctx.response().json
        expect(state.obj("roleStatus")["decision"]?.toString() != "7" && "results" !in state) {
            "卸売業者の値が含まれている: $state"
        }
    }

    @Then("参加者「{}」に示される自分の立場の入力は {int} で、版は参加者「{}」に示される版と同じである")
    fun coHolderSeesSame(
        name: String,
        quantity: Int,
        other: String,
    ) {
        val mine = participantState(name).json.obj("roleStatus")
        val theirs = participantState(other).json.obj("roleStatus")
        expect(mine.number("decision") == quantity) { "入力が $quantity ではない: $mine" }
        expect(mine.number("decisionVersion") == theirs.number("decisionVersion")) { "版が違う: $mine / $theirs" }
    }

    // ---- 自動への切り替え ----

    @When("作成者が、立場「{}」を自動に切り替える")
    fun switch(perspective: String) {
        ctx.last = switchToAuto(perspective, ctx.game.facilitator)
        expect(ctx.response().status == ScenarioContext.HTTP_OK) {
            "自動に切り替えられない: ${ctx.response().status} ${ctx.response().text}"
        }
    }

    @Given("作成者が、立場「{}」を自動に切り替えている")
    fun switched(perspective: String) = switch(perspective)

    @When("参加者「{}」が、立場「{}」を自動に切り替えようとする")
    fun participantTriesToSwitch(
        name: String,
        perspective: String,
    ) {
        ctx.last = switchToAuto(perspective, participant(name).cookie)
    }

    @Then("自動の役割に、二次卸が「{}」で加わっている")
    fun wholesalerBecameAuto(label: String) {
        expect(autoRoles()["WHOLESALER"] == policy(label)) { "二次卸が自動になっていない: ${autoRoles()}" }
    }

    @Then("自動の役割には入力できないという理由で拒否される")
    fun roleIsAuto() {
        val response = ctx.response()
        expect(response.status == HTTP_UNPROCESSABLE && response.code() == "session.role_is_auto") {
            "自動の役割への入力の拒否ではない: ${response.status} ${response.text}"
        }
    }

    @Then("JSON の出力に、二次卸を第 {int} 週から自動に切り替えたことが記録されている")
    fun exportRecordsSwitch(week: Int) {
        val export = ctx.api.export(ctx.game.id, "json", ctx.game.facilitator)
        expect(export.status == ScenarioContext.HTTP_OK) { "出力できない: ${export.status} ${export.text}" }
        val switches = export.json.array("autoSwitches").map { it.jsonObject }
        expect(switches.any { it.text("role") == "WHOLESALER" && it.number("fromWeek") == week }) {
            "切り替えが記録されていない: $switches"
        }
    }
}
