package beergame.application

import beergame.domain.DisclosurePolicy
import beergame.domain.GameId
import beergame.domain.Role

/*
 * 観察（US4.1。B9）と観戦（US7.4。B19）。観察者と進行役が、プレイ中に見られる範囲。
 * 開示の規則は純粋関数 [forObservation]。公開範囲が「なし」なら合計を出さず、寄与者が 2 未満の週は、逆算を防ぐため値を出さずに理由を示す。
 * 公開範囲が「全立場を見せる」（みんなで体験の部屋だけ）なら、役割別の在庫・受注残・自分が出した発注と、その推移も出す（[Spectate]）。
 * どの公開範囲でも、受けた注文（小売店では消費者の需要そのもの）・入荷・将来の需要・参加コード・入力者・確定前の入力の値は、型に持たせない。
 */

/** 合計を出さない理由。画面が、利用者向けの文言を選ぶ。 */
enum class HiddenReason {
    /** 公開範囲が「なし」（進行役が、プレイ中の合計を見せない設定にした）。 */
    DISCLOSURE_NONE,

    /** 寄与者が 2 未満で、合計から個別の値を逆算できてしまう（BR-17）。 */
    CONTRIBUTORS_BELOW_MINIMUM,
}

/** 確定済みの 1 週のチーム合計。値を出さない週は [Hidden]（値を持たない）。 */
sealed interface ObservationWeek {
    val week: Int

    data class Visible(
        override val week: Int,
        val ordered: Int,
        val inventory: Int,
        val backlog: Int,
    ) : ObservationWeek

    data class Hidden(
        override val week: Int,
        val reason: HiddenReason,
    ) : ObservationWeek
}

/** 合計の開示。[policy] が「なし」なら [weeks] は空で、[hiddenReason] に理由が入る。 */
data class ObservationTotals(
    val policy: DisclosurePolicy,
    val hiddenReason: HiddenReason?,
    val weeks: List<ObservationWeek>,
)

/** 観戦の 1 役割の値（B19）。現在の在庫・受注残と、最後に確定した週に自分が出した発注（まだ無ければ null）。受けた注文は持たない。 */
data class SpectateRole(
    val role: Role,
    val auto: Boolean,
    val inventory: Int,
    val backlog: Int,
    val lastOrder: Int?,
)

/** 観戦の発注の推移の 1 点（確定した週・役割・自分が出した発注）。 */
data class SpectateOrder(
    val week: Int,
    val role: Role,
    val order: Int,
)

/** 観戦の内容（全立場を見せるときだけ）。[submittedRoles] は当週に入力済みの人の立場の名前だけで、値は持たない。 */
data class Spectate(
    val roles: List<SpectateRole>,
    val history: List<SpectateOrder>,
    val submittedRoles: List<Role>,
)

/** 観察画面の内容。現在週と完了状況（入力済みの役割数）と、チーム合計。全立場を見せるときだけ [spectate] が付く。 */
data class Observation(
    val gameId: GameId,
    val status: GameStatus,
    val finalWeek: Int,
    val session: SessionSummary?,
    val totals: ObservationTotals,
    val versions: Versions,
    val spectate: Spectate? = null,
)

/** 寄与者がこの数に満たない週は、合計を出さない（1 役割だけの合計は、その役割の値そのもの）。 */
const val MIN_CONTRIBUTORS = 2

/** 主の読み取りから、観察者が読める項目だけを取り出す（観察者専用の読み取りポートが無い構成）。 */
internal fun ProjectedGame.toObservation(): ProjectedObservation =
    ProjectedObservation(status, finalWeek, session, teamTotals)

/**
 * 観察の開示。[head] は主の読み取りの行（公開範囲・版・役割別の値）、[rows] は観察者が読める投影。
 * 版は行より新しくならない（画面の再取得の合図）。確定した週だけ（投影が持つ週）を、週の順に返す。
 * 役割別の値は、公開範囲が「全立場を見せる」のときだけ [head] から取り出す（観察者用の読み取りは 3 表に限ったまま）。
 */
fun Disclosure.forObservation(
    head: ProjectedGame,
    rows: ProjectedObservation,
): Observation {
    val policy = head.disclosure
    return Observation(
        gameId = head.gameId,
        status = rows.status,
        finalWeek = rows.finalWeek,
        session = rows.session?.let { SessionSummary(it.status, it.week, it.submittedRoleCount) },
        totals =
            when (policy) {
                DisclosurePolicy.NONE -> ObservationTotals(policy, HiddenReason.DISCLOSURE_NONE, emptyList())
                DisclosurePolicy.TEAM_TOTAL, DisclosurePolicy.ALL_ROLES_LIVE -> totalsOf(policy, rows)
            },
        versions = head.versions,
        spectate = head.takeIf { policy == DisclosurePolicy.ALL_ROLES_LIVE }?.let(::spectateOf),
    )
}

private fun totalsOf(
    policy: DisclosurePolicy,
    rows: ProjectedObservation,
): ObservationTotals = ObservationTotals(policy, null, rows.teamTotals.sortedBy { it.week }.map(::weekOf))

private fun weekOf(total: ProjectedTeamTotal): ObservationWeek =
    if (total.contributors < MIN_CONTRIBUTORS) {
        ObservationWeek.Hidden(total.week, HiddenReason.CONTRIBUTORS_BELOW_MINIMUM)
    } else {
        ObservationWeek.Visible(total.week, total.ordered, total.inventory, total.backlog)
    }

/** 観戦の表の列の順（小売店から工場へ。S14）。ドメインの役割の順（工場から）の逆。 */
private val SPECTATE_ORDER: List<Role> = Role.entries.reversed()

/** 観戦の内容。受けた注文（`orders`）と入荷（`arrivals`・`shipped`）は読まない（AC7.4.4）。 */
private fun spectateOf(game: ProjectedGame): Spectate {
    val history =
        game.results
            .sortedWith(compareBy({ it.week }, { SPECTATE_ORDER.indexOf(it.role) }))
            .map { SpectateOrder(it.week, it.role, it.ordered) }
    val lastOrders = history.associate { it.role to it.order }
    val autoRoles = game.settings.autoRoles.keys
    return Spectate(
        roles =
            SPECTATE_ORDER.mapNotNull { role ->
                game.roleStates[role]?.let { state ->
                    SpectateRole(role, role in autoRoles, state.inventory, state.backlog, lastOrders[role])
                }
            },
        history = history,
        submittedRoles =
            game.session
                ?.takeIf { it.status != SessionStatus.ENDED }
                ?.let { SPECTATE_ORDER.filter { role -> role in game.decisions && role !in autoRoles } }
                .orEmpty(),
    )
}
