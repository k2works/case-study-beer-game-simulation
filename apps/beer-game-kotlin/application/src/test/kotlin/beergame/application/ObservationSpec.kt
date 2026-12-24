package beergame.application

import beergame.domain.DisclosurePolicy
import beergame.domain.Editor
import beergame.domain.GameId
import beergame.domain.ParticipantId
import beergame.domain.Role
import beergame.domain.StreamVersion
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import java.time.Instant
import java.util.UUID

/*
 * 観察の開示の規則（B9。AC4.1.1・AC4.1.3）と、観戦の開示（B19。AC7.4.1・AC7.4.3・AC7.4.4）。純粋関数として確かめる。
 * 確定の寄与者が常に 4 役割のため、寄与者が 2 未満の週（AC4.1.3 の前半）は、受入では作れない。ここで、投影の行を直接与えて確かめる。
 */

private val GAME = GameId(UUID(5L, 5L))
private val VERSIONS = Versions(StreamVersion.of(7L).ok(), StreamVersion.of(9L).ok())
private val SAVED_AT = Instant.parse("2026-12-07T00:00:00Z")

private fun total(
    week: Int,
    contributors: Int = 4,
) = ProjectedTeamTotal(week, ordered = 16 + week, inventory = 40 + week, backlog = week, contributors = contributors)

private fun rows(vararg totals: ProjectedTeamTotal) =
    ProjectedObservation(
        status = GameStatus.STARTED,
        finalWeek = 5,
        session = ProjectedSession(SessionStatus.ACTIVE, 3, 2),
        teamTotals = totals.toList(),
    )

/** 主の読み取りの行。[received] は受けた注文（`orders`。小売店では需要そのもの）と入荷の値で、観戦に出てはならない。 */
private fun head(
    policy: DisclosurePolicy,
    received: Int = 7771,
    session: ProjectedSession? = ProjectedSession(SessionStatus.ACTIVE, 3, 2),
    decided: Set<Role> = setOf(Role.RETAILER, Role.DISTRIBUTOR),
) = ProjectedGame(
    gameId = GAME,
    status = GameStatus.STARTED,
    finalWeek = 5,
    joinCode = "JOINCODE0001",
    settings =
        SettingsSummary(
            "SCENARIO",
            emptyList(),
            autoRoles = mapOf(Role.DISTRIBUTOR to "PASS_THROUGH", Role.FACTORY to "RESTORE_INVENTORY"),
        ),
    participants = emptyList(),
    session = session,
    roleStates =
        Role.entries.associateWith {
            ProjectedRoleState(10 + it.ordinal, it.ordinal, received, received, 0L, 2)
        },
    decisions =
        decided.associateWith {
            ProjectedDecision(3, 900 + it.ordinal, 1, Editor.ByParticipant(ParticipantId(UUID(1L, 1L))), SAVED_AT)
        },
    results =
        (1..2).flatMap { week ->
            Role.entries.map {
                ProjectedWeekResult(
                    week,
                    it,
                    received,
                    received,
                    10 * week + it.ordinal,
                    10 + it.ordinal,
                    it.ordinal,
                    0L,
                    0L,
                )
            }
        },
    versions = VERSIONS,
    disclosure = policy,
    teamTotals = listOf(total(1)),
)

private fun observe(
    policy: DisclosurePolicy,
    observation: ProjectedObservation,
): Observation = Disclosure.forObservation(head(policy), observation)

class ObservationSpec :
    FunSpec({
        test("[B9/AC4.1.1] Given 公開範囲がチーム合計 When 観察を作る Then 現在週・入力済みの役割数・確定した週の合計が、週の順で返る") {
            val observation = observe(DisclosurePolicy.TEAM_TOTAL, rows(total(2), total(1)))

            observation.gameId shouldBe GAME
            observation.session shouldBe SessionSummary(SessionStatus.ACTIVE, 3, 2)
            observation.status shouldBe GameStatus.STARTED
            observation.finalWeek shouldBe 5
            observation.versions shouldBe VERSIONS
            observation.totals.hiddenReason shouldBe null
            observation.totals.weeks shouldContainExactly
                listOf(ObservationWeek.Visible(1, 17, 41, 1), ObservationWeek.Visible(2, 18, 42, 2))
        }

        test("[B9/AC4.1.3] Given 公開範囲が「なし」 When 観察を作る Then 合計は返さず、理由 DISCLOSURE_NONE を示す（現在週と完了状況は返す）") {
            val observation = observe(DisclosurePolicy.NONE, rows(total(1), total(2)))

            observation.totals shouldBe
                ObservationTotals(DisclosurePolicy.NONE, HiddenReason.DISCLOSURE_NONE, emptyList())
            observation.session shouldBe SessionSummary(SessionStatus.ACTIVE, 3, 2)
        }

        test("[B9/AC4.1.3] Given 寄与者が 2 未満の週 When 観察を作る Then その週は値を出さず、理由を示す。2 以上の週は出す（境界）") {
            val observation = observe(DisclosurePolicy.TEAM_TOTAL, rows(total(1, 1), total(2, 2), total(3, 0)))

            observation.totals.weeks shouldContainExactly
                listOf(
                    ObservationWeek.Hidden(1, HiddenReason.CONTRIBUTORS_BELOW_MINIMUM),
                    ObservationWeek.Visible(2, 18, 42, 2),
                    ObservationWeek.Hidden(3, HiddenReason.CONTRIBUTORS_BELOW_MINIMUM),
                )
        }

        test("[B9] Given セッションがまだ無い（準備中） When 観察を作る Then セッションの項目は無く、合計は空") {
            val observation =
                observe(DisclosurePolicy.TEAM_TOTAL, ProjectedObservation(GameStatus.PREPARING, 5, null, emptyList()))

            observation.session shouldBe null
            observation.totals.weeks shouldBe emptyList()
        }

        test("[B9] 主の読み取りから、観察者が読める項目だけを取り出す") {
            head(DisclosurePolicy.TEAM_TOTAL).toObservation() shouldBe
                ProjectedObservation(
                    GameStatus.STARTED,
                    5,
                    ProjectedSession(SessionStatus.ACTIVE, 3, 2),
                    listOf(total(1)),
                )
        }

        context("[B19] 観戦（全立場を見せる）") {
            val live = Disclosure.forObservation(head(DisclosurePolicy.ALL_ROLES_LIVE), rows(total(1), total(2)))
            val spectate = checkNotNull(live.spectate)

            // 値は役割の ordinal から作る（工場 0・一次卸 1・二次卸 2・小売店 3）。並びは、観戦の表と同じ小売店から工場への順。
            test("[AC7.4.1] 4 役割の、現在の在庫・受注残と、最後に確定した週の自分の発注を、小売店から工場の順に返す。自動の役割を示す") {
                spectate.roles shouldContainExactly
                    listOf(
                        SpectateRole(Role.RETAILER, auto = false, inventory = 13, backlog = 3, lastOrder = 23),
                        SpectateRole(Role.WHOLESALER, auto = false, inventory = 12, backlog = 2, lastOrder = 22),
                        SpectateRole(Role.DISTRIBUTOR, auto = true, inventory = 11, backlog = 1, lastOrder = 21),
                        SpectateRole(Role.FACTORY, auto = true, inventory = 10, backlog = 0, lastOrder = 20),
                    )
            }
            test("[AC7.4.1] 確定した週ごと・役割ごとの発注の推移を、週の順、週の中は小売店から工場の順に返す") {
                spectate.history.take(Role.entries.size + 1) shouldContainExactly
                    listOf(
                        SpectateOrder(1, Role.RETAILER, 13),
                        SpectateOrder(1, Role.WHOLESALER, 12),
                        SpectateOrder(1, Role.DISTRIBUTOR, 11),
                        SpectateOrder(1, Role.FACTORY, 10),
                        SpectateOrder(2, Role.RETAILER, 23),
                    )
                spectate.history.size shouldBe 2 * Role.entries.size
            }
            test("[AC7.4.1] 当週に入力済みの立場は、人の立場の名前だけを返す（自動の役割と、入力の値は含めない）") {
                spectate.submittedRoles shouldContainExactly listOf(Role.RETAILER)
            }
            test("[AC7.4.1] チーム合計も、チーム合計のみと同じく返す") {
                live.totals shouldBe
                    ObservationTotals(
                        DisclosurePolicy.ALL_ROLES_LIVE,
                        null,
                        listOf(ObservationWeek.Visible(1, 17, 41, 1), ObservationWeek.Visible(2, 18, 42, 2)),
                    )
            }
            test("[AC7.4.1] 終了したゲームでは、入力済みの立場は空") {
                val ended =
                    Disclosure.forObservation(
                        head(DisclosurePolicy.ALL_ROLES_LIVE, session = ProjectedSession(SessionStatus.ENDED, 5, 0)),
                        rows(),
                    )
                checkNotNull(ended.spectate).submittedRoles shouldBe emptyList()
            }
            test("[AC7.4.1] 確定した週がまだ無ければ、最後の発注は無く、推移は空") {
                val fresh =
                    Disclosure.forObservation(
                        head(DisclosurePolicy.ALL_ROLES_LIVE).copy(results = emptyList(), session = null),
                        rows(),
                    )
                val view = checkNotNull(fresh.spectate)
                view.roles.map { it.lastOrder } shouldBe List(Role.entries.size) { null }
                view.history shouldBe emptyList()
                view.submittedRoles shouldBe emptyList()
            }
            test("[AC7.4.4] 受けた注文（小売店では需要）と入荷は、観戦の内容に依らない（性質）") {
                checkAll(Arb.int(0..100_000), Arb.int(0..100_000)) { a, b ->
                    val first = Disclosure.forObservation(head(DisclosurePolicy.ALL_ROLES_LIVE, received = a), rows())
                    val second = Disclosure.forObservation(head(DisclosurePolicy.ALL_ROLES_LIVE, received = b), rows())
                    first shouldBe second
                }
            }
        }

        test("[B19/AC7.4.3] チーム合計のみ・「なし」では、観戦の役割別の値を返さない（観察と同じ内容）") {
            observe(DisclosurePolicy.TEAM_TOTAL, rows(total(1))).spectate shouldBe null
            observe(DisclosurePolicy.NONE, rows(total(1))).spectate shouldBe null
        }
    })
