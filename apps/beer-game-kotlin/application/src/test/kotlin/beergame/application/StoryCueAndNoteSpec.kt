package beergame.application

import beergame.domain.AutoPlayerPolicy
import beergame.domain.GameEvent
import beergame.domain.GameId
import beergame.domain.ParticipantId
import beergame.domain.Role
import beergame.domain.StoryCueId
import beergame.domain.StreamType
import beergame.domain.StreamVersion
import beergame.domain.ValidationError
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import java.util.UUID

private val PLAYER = ParticipantId(UUID.randomUUID())

private val SOLO = CreateExperienceInput(Role.RETAILER, AutoPlayerPolicy.PassThrough, retentionDays = 90)

/** 進行中の体験のゲーム（[PLAYER] が [role] を受け持つ）。[week] が当週。 */
private fun inProgress(
    week: Int,
    role: Role = Role.RETAILER,
    settings: SettingsSummary = SettingsSummary("SCENARIO", emptyList(), "AUTO"),
    status: GameStatus = GameStatus.STARTED,
) = ProjectedGame(
    gameId = GameId(UUID.randomUUID()),
    status = status,
    finalWeek = 24,
    joinCode = "JOINCODE0001",
    settings = settings,
    participants = listOf(ProjectedParticipant(PLAYER, "体験者", role)),
    session = ProjectedSession(SessionStatus.ACTIVE, week, 0),
    roleStates = emptyMap(),
    decisions = emptyMap(),
    results = emptyList(),
    versions = Versions(StreamVersion.of(9L).ok(), StreamVersion.of(3L).ok()),
)

private fun cueOf(game: ProjectedGame): StoryCueId? =
    (Disclosure.forParticipant(game, PLAYER, null).ok().view as SnapshotView.Participant).storyCue

private fun World.solo(
    input: CreateExperienceInput = SOLO,
    key: String = "exp",
): CommandOutcome = runBlocking { ports.createExperience(input, meta(key)) }.ok()

private fun World.saveWithNote(
    outcome: CommandOutcome,
    note: String?,
    key: String = "save-note",
    quantity: Int = 4,
) = runBlocking {
    ports.saveDecision(
        outcome.gameId,
        SaveDecisionInput(Role.RETAILER, 1, quantity, 0, note),
        meta(key, checkNotNull(outcome.issued).raw),
    )
}

/** 物語の手がかりと判断メモ（US7.3。B21）。規則そのもの（どの立場のどの週か・長さ）は domain の試験が持つ。 */
class StoryCueAndNoteSpec :
    FunSpec({
        context("[US7.3/AC7.3.1・AC7.3.2] 参加者の状態には、自分の立場の当週の手がかりだけが付く") {
            test("小売店の第 4 週には手がかりがあり、第 3 週・第 5 週には無い") {
                cueOf(inProgress(4)) shouldBe StoryCueId.RETAILER_WEEK_4
                cueOf(inProgress(3)) shouldBe null
                cueOf(inProgress(5)) shouldBe null
            }
            test("同じ第 4 週でも、ほかの立場の参加者には付かない") {
                cueOf(inProgress(4, role = Role.WHOLESALER)) shouldBe null
                cueOf(inProgress(6, role = Role.WHOLESALER)) shouldBe StoryCueId.WHOLESALER_WEEK_6
            }
            test("[AC7.3.3] 作成時に切ったゲーム、体験でないゲーム、終了したゲームには付かない") {
                val off = SettingsSummary("SCENARIO", emptyList(), "AUTO", storyCues = false)
                cueOf(inProgress(4, settings = off)) shouldBe null
                cueOf(inProgress(4, settings = SettingsSummary.KIT)) shouldBe null
                cueOf(inProgress(4, status = GameStatus.ENDED)) shouldBe null
            }
        }

        context("[US7.3/AC7.3.3] 手がかりの有無は、作成の入力で決まる") {
            test("一人で体験を、手がかりを切って作ると、設定に残る") {
                val world = World()
                val outcome = world.solo(SOLO.copy(storyCues = false))

                val created = world.store.payloads<GameEvent.GameCreated>(outcome.gameId, StreamType.GAME).single()
                created.settings.storyCues shouldBe false
            }
            test("みんなで体験の部屋を、手がかりを切って作ると、設定に残る") {
                val world = World()
                val input = CreateExperienceRoomInput(AutoPlayerPolicy.PassThrough, 90, storyCues = false)
                val outcome = runBlocking { world.ports.createExperienceRoom(input, meta("room")) }.ok()

                val created = world.store.payloads<GameEvent.GameCreated>(outcome.gameId, StreamType.GAME).single()
                created.settings.storyCues shouldBe false
            }
        }

        context("[US7.3/AC7.3.4] 判断メモは、発注の保存と同じトランザクションで、周辺ストアに置く") {
            test("メモを付けて保存すると、役割と週の行として残り、イベントには入らない") {
                val world = World()
                val outcome = world.solo()

                world.saveWithNote(outcome, "  様子を見る ").ok()

                world.store.decisionNotes shouldBe mapOf(Triple(outcome.gameId, Role.RETAILER, 1) to "様子を見る")
                world.store
                    .events(outcome.gameId, StreamType.SESSION)
                    .none { it.payload.toString().contains("様子を見る") } shouldBe true
            }
            test("メモの項目が無い保存は、メモを変えない。空のメモは消す") {
                val world = World()
                val outcome = world.solo()
                world.saveWithNote(outcome, "残す文", key = "first").ok()

                world.saveWithNote(outcome, null, key = "second", quantity = 5)

                world.store.decisionNotes.values shouldContainExactly listOf("残す文")
            }
            test("141 文字のメモは、何も保存せず、項目の誤りとして返す") {
                val world = World()
                val outcome = world.solo()

                val failure = world.saveWithNote(outcome, "考".repeat(141)).err()

                failure shouldBe AppFailure.Invalid(arrow.core.nonEmptyListOf(ValidationError.DecisionNoteTooLong(141)))
                world.store.decisionNotes shouldBe emptyMap()
            }
            test("体験でないゲームの発注にメモを付けると、項目の誤りとして返し、入力も保存しない") {
                val world = World()
                val game = world.started()
                val seat = game.seats[Role.RETAILER]

                val failure =
                    runBlocking {
                        world.ports.saveDecision(
                            game.gameId,
                            SaveDecisionInput(Role.RETAILER, 1, 4, 0, "メモ"),
                            meta("kit-note", seat.credential),
                        )
                    }.err()

                failure shouldBe AppFailure.Invalid(arrow.core.nonEmptyListOf(ValidationError.DecisionNoteNotAllowed))
                world.store.decisionNotes shouldBe emptyMap()
            }
        }

        context("[US7.5/AC7.5.4] 判断メモは、終了後の振り返りでだけ、週の順に見せる") {
            test("終了した体験の振り返りに、第 1 週と第 3 週のメモが、記入者なしで週の順に並ぶ") {
                val world = World()
                val outcome = world.solo()
                val credential = checkNotNull(outcome.issued).raw
                listOf(3 to "第 3 週の判断", 1 to "第 1 週の判断", 2 to null).sortedBy { it.first }.forEach { (week, note) ->
                    runBlocking {
                        world.ports.saveDecision(
                            outcome.gameId,
                            SaveDecisionInput(Role.RETAILER, week, 4, 0, note),
                            meta("week-$week", credential),
                        )
                    }.ok()
                }
                world.projectedGame = inProgress(24, status = GameStatus.ENDED).copy(gameId = outcome.gameId)

                val review = runBlocking { world.ports.review(outcome.gameId, credential) }.ok()

                checkNotNull(review.experience).notes shouldContainExactly
                    listOf(
                        DecisionNoteEntry(Role.RETAILER, 1, "第 1 週の判断"),
                        DecisionNoteEntry(Role.RETAILER, 3, "第 3 週の判断"),
                    )
            }

            test("体験でないゲームの振り返りでは、判断メモを読まない") {
                val world = World()
                val game = world.started()
                world.projectedGame =
                    inProgress(3, settings = SettingsSummary.KIT, status = GameStatus.ENDED).copy(gameId = game.gameId)
                world.clearCalls()

                val review = runBlocking { world.ports.review(game.gameId, game.facilitator) }.ok()

                review.experience shouldBe null
                world.calls.contains("decisionNotes") shouldBe false
            }
        }
    })
