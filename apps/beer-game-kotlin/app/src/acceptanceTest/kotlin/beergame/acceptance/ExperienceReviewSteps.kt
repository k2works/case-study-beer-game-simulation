package beergame.acceptance

import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val EXPERIENCE = "experience"

/**
 * 体験の振り返り（US7.5。B20）のステップ定義。体験の振り返りは、既存の振り返り（`GET /games/{id}/review`）の
 * 任意の項目 `experience`。取得の拒否と結果の一覧の確認は、振り返り（[ReviewSteps]）のステップを使う。薄く保つ。
 */
class ExperienceReviewSteps {
    private val ctx get() = Scenario.current

    private fun experience(): JsonObject {
        val response = ctx.response()
        expect(response.status == ScenarioContext.HTTP_OK) { "振り返りを取得できない: ${response.status} ${response.text}" }
        expect(EXPERIENCE in response.json) { "体験の振り返りが付いていない: ${response.text}" }
        return response.json.obj(EXPERIENCE)
    }

    private fun rows(name: String): List<JsonObject> = experience().array(name).map { it.jsonObject }

    // ---- 取得 ----

    @When("体験者が振り返りを取得する")
    fun playerFetches() {
        playerTriesToFetch()
        expect(ctx.response().status == ScenarioContext.HTTP_OK) {
            "取得できない: ${ctx.response().status} ${ctx.response().text}"
        }
    }

    @When("体験者が振り返りを取得しようとする")
    fun playerTriesToFetch() {
        ctx.last =
            ctx.api.review(
                ctx.game.id,
                ctx.game.participants
                    .single()
                    .cookie,
            )
    }

    @Given("参加者「{}」と「{}」が、第 {int} 週から第 {int} 週まで、毎週の発注として {int} を保存している")
    fun bothSaveEveryWeek(
        first: String,
        second: String,
        firstWeek: Int,
        lastWeek: Int,
        quantity: Int,
    ) {
        // 人の立場がそろうと週が確定する（自動確定）ので、週ごとに 2 人が保存する
        (firstWeek..lastWeek).forEach { week ->
            listOf(first, second).forEach { name ->
                val cookie = ctx.game.participantNamed(name).cookie
                val saved = ctx.api.saveDecision(ctx.game.id, week, quantity.toString(), cookie)
                expect(
                    saved.status == ScenarioContext.HTTP_OK,
                ) { "$name が第 $week 週を保存できない: ${saved.status} ${saved.text}" }
            }
        }
    }

    // ---- 需要・倍率・参考値 ----

    @Then("振り返りの消費者需要は、第 1 週が {int} で、第 2 週から第 {int} 週までが {int} である")
    fun demandDisclosed(
        firstWeek: Int,
        lastWeek: Int,
        rest: Int,
    ) {
        val actual = rows("demand").map { it.number("week") to it.number("quantity") }
        val expected = listOf(1 to firstWeek) + (2..lastWeek).map { it to rest }
        expect(actual == expected) { "消費者需要が違う: $actual" }
    }

    @Then("振り返りの増幅の倍率は、小売店 {}、二次卸 {}、一次卸 {}、工場 {} である")
    fun amplification(
        retailer: String,
        wholesaler: String,
        distributor: String,
        factory: String,
    ) {
        val expected =
            mapOf(
                "RETAILER" to retailer.toDouble(),
                "WHOLESALER" to wholesaler.toDouble(),
                "DISTRIBUTOR" to distributor.toDouble(),
                "FACTORY" to factory.toDouble(),
            )
        val actual = rows("amplification").associate { it.text("role") to it.getValue("ratio").jsonPrimitive.double }
        expect(actual == expected) { "増幅の倍率が違う: $actual" }
    }

    @Then("振り返りの書籍の参考値は、小売店 {int} 件、二次卸 {int} 件、工場 {int} 件で、一次卸は無い")
    fun bookReferenceCounts(
        retailer: Int,
        wholesaler: Int,
        factory: Int,
    ) {
        val counts = rows("bookReferences").groupBy { it.text("role") }.mapValues { it.value.size }
        val expected = mapOf("RETAILER" to retailer, "WHOLESALER" to wholesaler, "FACTORY" to factory)
        expect(counts == expected) { "書籍の参考値の件数が違う: $counts" }
    }

    @Then("書籍の参考値の{word}の第 {int} 週は {int} である")
    fun bookReferenceValue(
        label: String,
        week: Int,
        value: Int,
    ) {
        val role = Role.ofLabel(label).apiName
        val row = rows("bookReferences").single { it.text("role") == role && it.number("week") == week }
        expect(row.number("inventory") == value) { "${label}の第 $week 週の参考値が違う: $row" }
    }

    @Then("振り返りに、体験の需要・倍率・書籍の参考値は含まれない")
    fun noExperience() {
        val response = ctx.response()
        expect(response.status == ScenarioContext.HTTP_OK) { "振り返りを取得できない: ${response.status} ${response.text}" }
        expect(EXPERIENCE !in response.json) { "体験でないゲームに体験の振り返りが付いている: ${response.text}" }
    }
}
