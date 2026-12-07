package beergame.application

import beergame.domain.BookReference
import beergame.domain.ExperienceScenario
import beergame.domain.Role
import beergame.domain.ScenarioId
import java.math.BigDecimal
import java.math.RoundingMode

/*
 * 体験の振り返り（US7.5。B20）。既存の振り返り（全役割の全週の結果）に、要求時の純粋関数で付け足す。
 * 投影・イベント・スキーマは増やさない。需要は小売店の受けた注文から取り、設定の需要系列は読まない（1 か所から導く）。
 */

/** 消費者需要の 1 週（AC7.5.1）。終了後だけ開示する。 */
data class WeekDemand(
    val week: Int,
    val quantity: Int,
)

/** 役割の増幅の倍率（AC7.5.2）。[ratio] は注文の最大値 ÷ 需要の最大値。需要の最大値が 0 なら null。 */
data class Amplification(
    val role: Role,
    val maxOrder: Int,
    val ratio: Double?,
)

/** 体験の振り返り。体験シナリオのゲームの振り返りにだけ付く。 */
data class ExperienceReview(
    val scenario: ScenarioId,
    val demand: List<WeekDemand>,
    val amplification: List<Amplification>,
    val bookReferences: List<BookReference>,
    /** 判断メモ（AC7.5.4。B21）。週の順、同じ週は小売店から工場の順。周辺ストアから、振り返りの要求時に付ける。 */
    val notes: List<DecisionNoteEntry> = emptyList(),
)

/** 振り返りで立場を並べる順（小売店から工場へ。S15）。ドメインの役割の順（工場から）の逆。 */
private val REVIEW_ORDER: List<Role> = Role.entries.reversed()

/** 倍率の小数の桁数。 */
private const val RATIO_SCALE = 1

/** 終了したゲームの結果から、体験の振り返りを作る。 */
internal fun experienceReviewOf(
    scenario: ScenarioId,
    results: List<ProjectedWeekResult>,
): ExperienceReview {
    val demand =
        results
            .filter { it.role == Role.RETAILER }
            .sortedBy { it.week }
            .map { WeekDemand(it.week, it.orders) }
    val peakDemand = demand.maxOfOrNull { it.quantity } ?: 0
    val amplification =
        REVIEW_ORDER.map { role ->
            val peak = results.filter { it.role == role }.maxOfOrNull { it.ordered } ?: 0
            Amplification(role, peak, ratio(peak, peakDemand))
        }
    return ExperienceReview(scenario, demand, amplification, ExperienceScenario.bookReferences(scenario))
}

private fun ratio(
    peak: Int,
    peakDemand: Int,
): Double? =
    peakDemand.takeIf { it > 0 }?.let {
        BigDecimal(peak).divide(BigDecimal(it), RATIO_SCALE, RoundingMode.HALF_UP).toDouble()
    }
