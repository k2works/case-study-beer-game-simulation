package beergame.application

import beergame.domain.ExperienceScenario
import beergame.domain.GameId
import beergame.domain.Role
import beergame.domain.ScenarioId
import beergame.domain.StreamVersion
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import java.util.UUID

private val SCENARIO_SETTINGS = SettingsSummary("SCENARIO", emptyList(), "AUTO")

/** 役割ごとの週の発注（[orders] の i 番目が第 i+1 週）と、小売店の受けた注文（需要）から、終了したゲームを作る。 */
private fun ended(
    demand: List<Int>,
    orders: Map<Role, List<Int>>,
    settings: SettingsSummary = SCENARIO_SETTINGS,
) = ProjectedGame(
    gameId = GameId(UUID.randomUUID()),
    status = GameStatus.ENDED,
    finalWeek = demand.size,
    joinCode = "JOINCODE0001",
    settings = settings,
    participants = emptyList(),
    session = null,
    roleStates = emptyMap(),
    decisions = emptyMap(),
    results =
        demand.indices.flatMap { index ->
            Role.entries.map { role ->
                val received = if (role == Role.RETAILER) demand[index] else 0
                ProjectedWeekResult(index + 1, role, received, 0, orders.getValue(role)[index], 0, 0, 0L, 0L)
            }
        },
    versions = Versions(StreamVersion.of(9L).ok(), null),
)

private fun flat(
    weeks: Int,
    quantity: Int,
): Map<Role, List<Int>> = Role.entries.associateWith { List(weeks) { quantity } }

private fun experienceOf(game: ProjectedGame): ExperienceReview =
    Disclosure
        .forReview(game)
        .ok()
        .experience
        .shouldNotBeNull()

/** 体験の振り返り（US7.5。B20）。既存の振り返りに、要求時の純粋関数で付ける。 */
class ExperienceReviewSpec :
    FunSpec({
        test("[US7.5/AC7.5.1] 体験のゲームでは、小売店の受けた注文を週の順に、消費者需要として開示する") {
            val experience = experienceOf(ended(listOf(4, 8, 8), flat(3, 8)))

            experience.demand.map { it.week to it.quantity } shouldContainExactly listOf(1 to 4, 2 to 8, 3 to 8)
        }

        test("[US7.5/AC7.5.2] 倍率は、役割の注文の最大値 ÷ 需要の最大値（小数第 1 位で四捨五入）。小売店から工場の順") {
            val orders =
                mapOf(
                    Role.RETAILER to listOf(8, 12, 8),
                    Role.WHOLESALER to listOf(8, 20, 8),
                    Role.DISTRIBUTOR to listOf(8, 8, 30),
                    Role.FACTORY to listOf(0, 0, 0),
                )
            val experience = experienceOf(ended(listOf(4, 8, 8), orders))

            experience.amplification.map { Triple(it.role, it.maxOrder, it.ratio) } shouldContainExactly
                listOf(
                    Triple(Role.RETAILER, 12, 1.5),
                    Triple(Role.WHOLESALER, 20, 2.5),
                    Triple(Role.DISTRIBUTOR, 30, 3.8),
                    Triple(Role.FACTORY, 0, 0.0),
                )
        }

        test("[US7.5/AC7.5.2] 需要の最大値が 0 なら、倍率は出さない（割れないため）") {
            experienceOf(ended(listOf(0, 0), flat(2, 4))).amplification.all { it.ratio == null } shouldBe true
        }

        test("[US7.5/AC7.5.2] 性質: 需要と注文を同じ数だけ倍にしても、倍率は変わらず、0 以上である") {
            checkAll(Arb.list(Arb.int(1..50), 1..10), Arb.int(0..60), Arb.int(2..5)) { demand, peak, factor ->
                val orders = Role.entries.associateWith { role -> demand.map { it + role.ordinal * peak / 4 } }
                val base = experienceOf(ended(demand, orders)).amplification
                val scaled =
                    experienceOf(
                        ended(demand.map { it * factor }, orders.mapValues { (_, list) -> list.map { it * factor } }),
                    ).amplification

                scaled.map { it.ratio } shouldBe base.map { it.ratio }
                base.all { (it.ratio ?: 0.0) >= 0.0 } shouldBe true
            }
        }

        test("[US7.5/AC7.5.3] 書籍の参考値は、シナリオの定数をそのまま付ける（計算に使わない）") {
            experienceOf(ended(listOf(4, 8), flat(2, 8))).bookReferences shouldBe
                ExperienceScenario.bookReferences(ScenarioId.LOVERS_BEER)
        }

        test("[US7.5] 体験でないゲーム（キット準拠）の振り返りには、体験の情報を付けない") {
            Disclosure
                .forReview(ended(listOf(4, 8), flat(2, 8), SettingsSummary.KIT))
                .ok()
                .experience
                .shouldBeNull()
        }
    })
