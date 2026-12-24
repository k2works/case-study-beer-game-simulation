package beergame.domain

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.checkAll

private const val ITERATIONS = 300

private val unitsArb: Arb<Units> = Arb.int(0..5000).map { u(it) }

/** 自動プレイヤーが見る週初の状態（在庫・受注残・受注が任意）。 */
private val stateArb: Arb<RoleState> =
    Arb.list(unitsArb, 3..3).map { v ->
        RoleState(
            inventory = v[0],
            backlog = v[1],
            orderPipeline = Pipeline(emptyList()),
            deliveryPipeline = Pipeline(emptyList()),
            cumulativeCost = Money.ZERO,
            arrivals = u(0),
            orders = v[2],
        )
    }

private val policyArb: Arb<AutoPlayerPolicy> =
    Arb.int(0..1).map { if (it == 0) AutoPlayerPolicy.PassThrough else AutoPlayerPolicy.RestoreInventory.DEFAULT }

private fun stateOf(
    inventory: Int,
    backlog: Int,
    orders: Int,
): RoleState =
    RoleState(
        inventory = u(inventory),
        backlog = u(backlog),
        orderPipeline = Pipeline(emptyList()),
        deliveryPipeline = Pipeline(emptyList()),
        cumulativeCost = Money.ZERO,
        arrivals = u(0),
        orders = u(orders),
    )

/** 体験シナリオの需要（第 1 週は 4、第 2〜24 週は 8。BR-20）。 */
private val experienceSettings = settingsOf(listOf(4) + List(23) { 8 })

/**
 * 人が小売店だけを受け持ち、毎週の受注と同数を発注する。ほかの 3 役割は [policy] の自動プレイヤー。
 * 返り値は役割別の、全週の発注の最大値。
 */
private fun maxOrdersWhenRetailerPassesOrders(policy: AutoPlayerPolicy): RoleMap<Int> {
    val initial = KitPreset.initialStates(experienceSettings.demand)
    val weeks = 1..experienceSettings.finalWeek.value
    val outcomes = weeks.runningFold(initial to emptyList<WeekOutcome>(), stepWith(policy)).flatMap { it.second }
    return RoleMap.of { role -> outcomes.maxOf { it.results[role].ordered.value } }
}

/** 1 週進める。小売店は人として受注と同数を、ほかの役割は [policy] で発注する。 */
private fun stepWith(
    policy: AutoPlayerPolicy,
): (Pair<RoleMap<RoleState>, List<WeekOutcome>>, Int) -> Pair<RoleMap<RoleState>, List<WeekOutcome>> =
    { (states, _), week ->
        val decided = states.map { role, state -> decide(role, state, policy) }
        val outcome = simulateWeek(experienceSettings, w(week), states, decided)
        outcome.nextStates to listOf(outcome)
    }

private fun decide(
    role: Role,
    state: RoleState,
    policy: AutoPlayerPolicy,
): Quantity = if (role == Role.RETAILER) q(state.orders.value) else policy.orderFor(state)

class AutoPlayerSpec :
    FunSpec({
        test("[US7.1/AC7.1.3] 中継: 発注は、その週の受注と同数") {
            AutoPlayerPolicy.PassThrough.orderFor(stateOf(inventory = 3, backlog = 0, orders = 8)) shouldBe q(8)
        }

        test("[US7.1/AC7.1.3] 在庫を戻す: 受注 + 0.5 ×（12 − 在庫 + 受注残）") {
            val policy = AutoPlayerPolicy.RestoreInventory.DEFAULT
            policy.orderFor(stateOf(inventory = 12, backlog = 0, orders = 4)) shouldBe q(4)
            policy.orderFor(stateOf(inventory = 0, backlog = 6, orders = 8)) shouldBe q(17)
            policy.orderFor(stateOf(inventory = 30, backlog = 0, orders = 4)) shouldBe q(0)
        }

        test("[US7.1/AC7.1.3] 在庫を戻す: 端数は四捨五入（0.5 は切り上げ）") {
            val policy = AutoPlayerPolicy.RestoreInventory.DEFAULT
            // 4 + 0.5 × 1 = 4.5 → 5
            policy.orderFor(stateOf(inventory = 11, backlog = 0, orders = 4)) shouldBe q(5)
            // 4 + 0.5 × (−1) = 3.5 → 4
            policy.orderFor(stateOf(inventory = 13, backlog = 0, orders = 4)) shouldBe q(4)
        }

        test("[US7.1/AC7.1.3] 発注は 0〜1000 に収まる（任意の状態・進め方）") {
            checkAll(ITERATIONS, policyArb, stateArb) { policy, state ->
                (policy.orderFor(state).value in 0..Quantity.MAX) shouldBe true
            }
        }

        test("[US7.1/AC7.1.5] 決定論: 同じ状態なら、同じ発注") {
            checkAll(ITERATIONS, policyArb, stateArb) { policy, state ->
                policy.orderFor(state) shouldBe policy.orderFor(state)
            }
        }

        test("[US7.1/AC7.1.3] 中継は、受注が 1000 以下なら受注と同数") {
            checkAll(ITERATIONS, stateArb) { state ->
                val orders = minOf(state.orders.value, Quantity.MAX)
                AutoPlayerPolicy.PassThrough.orderFor(state.copy(orders = u(orders))) shouldBe q(orders)
            }
        }

        test("[US7.1] 増幅の golden: ほかが在庫を戻すと、上流ほど注文の最大値が大きい") {
            val max = maxOrdersWhenRetailerPassesOrders(AutoPlayerPolicy.RestoreInventory.DEFAULT)
            // 小売店 8 → 二次卸 18 → 一次卸 43 → 工場 54。待ち行列を見ない補充が、上流ほど注文を膨らませる
            max shouldBe RoleMap(factory = 54, distributor = 43, wholesaler = 18, retailer = 8)
            Role.entries.zipWithNext().forEach { (upstream, downstream) ->
                (max[upstream] > max[downstream]) shouldBe true
            }
        }

        test("[US7.1] 増幅の golden: ほかが中継だけなら、注文の最大値は 8 を超えない") {
            val max = maxOrdersWhenRetailerPassesOrders(AutoPlayerPolicy.PassThrough)
            max.values.forEach { (it <= 8) shouldBe true }
        }
    })
