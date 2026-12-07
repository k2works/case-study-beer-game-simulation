package beergame.domain

import arrow.core.left
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private val player: ParticipantId = pid(1)
private val playerActor: Actor = participantActor(1)
private val scenario: GameSettings = ExperienceScenario.settings(ScenarioId.LOVERS_BEER)

private fun createExperienceCommand(
    perspective: Role = Role.RETAILER,
    autoPolicy: AutoPlayerPolicy = AutoPlayerPolicy.RestoreInventory.DEFAULT,
    actor: Actor = anonymousActor,
): CreateExperience =
    CreateExperience(
        actor = actor,
        at = t0,
        gameId = gid,
        joinCode = joinCode,
        participantId = player,
        perspective = perspective,
        autoPolicy = autoPolicy,
        retentionDays = retention,
        facilitatorCredentialExpiresAt = facilitatorExpiry,
        participantCredentialExpiresAt = credentialExpiry,
    )

private fun experienceDecision(
    perspective: Role = Role.RETAILER,
    autoPolicy: AutoPlayerPolicy = AutoPlayerPolicy.RestoreInventory.DEFAULT,
): StartDecision =
    createExperience(GameState.NotCreated, SessionState.NotStarted, createExperienceCommand(perspective, autoPolicy))
        .valid("体験の作成")

private fun experienceSession(
    perspective: Role = Role.RETAILER,
    autoPolicy: AutoPlayerPolicy = AutoPlayerPolicy.RestoreInventory.DEFAULT,
): SessionState = sessionOf(*experienceDecision(perspective, autoPolicy).session.toTypedArray())

/** 一人で体験の、人が受け持たない 3 役割の方針（一次卸は常に中継。BR-18）。 */
private fun autoRolesFor(
    perspective: Role,
    autoPolicy: AutoPlayerPolicy,
): Map<Role, AutoPlayerPolicy> =
    Role.entries
        .filter { it != perspective }
        .associateWith { if (it == Role.DISTRIBUTOR) AutoPlayerPolicy.PassThrough else autoPolicy }

class ExperienceSpec :
    FunSpec({
        context("[US7.5/AC7.5.3] 書籍の参考値（ASM-07。振り返りで並べるだけで、計算に使わない）") {
            val references = ExperienceScenario.bookReferences(ScenarioId.LOVERS_BEER)

            test("小売業者 8 件・卸売業者 5 件・ビール工場 2 件で、一次卸（物語に無い）は無い") {
                references.groupingBy { it.role }.eachCount() shouldBe
                    mapOf(Role.RETAILER to 8, Role.WHOLESALER to 5, Role.FACTORY to 2)
            }
            test("週は、立場ごとに昇順で重ならず、シナリオの最終週の内にある") {
                Role.entries.forEach { role ->
                    val weeks = references.filter { it.role == role }.map { it.week }
                    weeks shouldBe weeks.sorted().distinct()
                }
                references.all { it.week in 1..scenario.finalWeek.value } shouldBe true
            }
            test("値は在庫（マイナスは受注残）。小売業者の第 9 週は -11、卸売業者の第 24 週は 220") {
                references.single { it.role == Role.RETAILER && it.week == 9 }.inventory shouldBe -11
                references.single { it.role == Role.WHOLESALER && it.week == 24 }.inventory shouldBe 220
            }
        }

        context("[US7.1/AC7.1.1] 体験シナリオ「ラバーズ・ビール」の値（BR-20）") {
            test("最終週 24、需要は第 1 週 4・第 2 週以降 8、キットの初期値、自動確定") {
                scenario.finalWeek shouldBe w(24)
                scenario.demand.asInts() shouldBe listOf(4) + List(23) { 8 }
                scenario.initial shouldBe KitPreset.initialConditions
                scenario.delays shouldBe KitPreset.delays
                scenario.costPolicy shouldBe KitPreset.costPolicy
                scenario.commitMode shouldBe CommitMode.AUTO
            }
            test("種別は体験シナリオ（需要がキットと違っても、カスタムにしない）") {
                scenario.kind() shouldBe SettingsKind.Scenario(ScenarioId.LOVERS_BEER)
            }
            test("シナリオでない設定の種別は、これまでどおり") {
                gameSettings().kind() shouldBe SettingsKind.Kit
            }
        }

        context("[US7.1/AC7.1.2] 一人で体験を始めると、作成・参加・割り当て・自動の割り当て・開始を 1 回で返す") {
            test("ゲームのイベントと、セッションの開始（自動の役割を含む）") {
                experienceDecision() shouldBe
                    StartDecision(
                        game =
                            listOf(
                                GameEvent.GameCreated(gid, joinCode, scenario, retention, facilitatorExpiry),
                                GameEvent.ParticipantJoined(player, credentialExpiry),
                                GameEvent.RoleAssigned(player, Role.RETAILER),
                                GameEvent.AutoPlayerAssigned(Role.FACTORY, AutoPlayerPolicy.RestoreInventory.DEFAULT),
                                GameEvent.AutoPlayerAssigned(Role.DISTRIBUTOR, AutoPlayerPolicy.PassThrough),
                                GameEvent.AutoPlayerAssigned(
                                    Role.WHOLESALER,
                                    AutoPlayerPolicy.RestoreInventory.DEFAULT,
                                ),
                                GameEvent.GameStarted(gid),
                            ),
                        session =
                            listOf(
                                SessionEvent.SessionStarted(
                                    gid,
                                    scenario,
                                    RoleMap(emptySet(), emptySet(), emptySet(), setOf(player)),
                                    KitPreset.initialStates(scenario.demand),
                                    CommitMode.AUTO,
                                    autoRolesFor(Role.RETAILER, AutoPlayerPolicy.RestoreInventory.DEFAULT),
                                ),
                            ),
                    )
            }

            listOf(Role.RETAILER, Role.WHOLESALER, Role.FACTORY).forEach { perspective ->
                test("立場 ${perspective.name} は人、ほかの 3 役割は自動") {
                    val data = sessionDataOf(experienceSession(perspective, AutoPlayerPolicy.PassThrough))
                    data.assignments[perspective] shouldBe setOf(player)
                    data.autoRoles shouldBe autoRolesFor(perspective, AutoPlayerPolicy.PassThrough)
                }
            }

            test("返したゲームのイベントを evolve すると、開始済みで、自動の役割を持つ") {
                val game = experienceDecision().game.fold<GameEvent, GameState>(GameState.NotCreated, ::evolveGame)
                (game is GameState.Started) shouldBe true
                gameDataOf(game).autoRoles shouldBe
                    autoRolesFor(Role.RETAILER, AutoPlayerPolicy.RestoreInventory.DEFAULT)
            }
        }

        context("[US7.1/AC7.1.3] 体験の作成を拒否する") {
            test("立場に一次卸は選べない（一次卸は常に自動の中継）") {
                createExperience(
                    GameState.NotCreated,
                    SessionState.NotStarted,
                    createExperienceCommand(perspective = Role.DISTRIBUTOR),
                ) shouldBe GameError.RoleNotPlayableInScenario(Role.DISTRIBUTOR).left()
            }
            test("作成済みのゲームには作れない") {
                createExperience(gameOf(gameCreated()), SessionState.NotStarted, createExperienceCommand()) shouldBe
                    GameError.AlreadyCreated.left()
            }
            test("作成は匿名の操作者だけができる") {
                createExperience(
                    GameState.NotCreated,
                    SessionState.NotStarted,
                    createExperienceCommand(actor = facilitatorActor),
                ) shouldBe GameError.Forbidden("作成は匿名の操作者だけができる").left()
            }
        }

        context("[US7.1/AC7.1.4] 人の立場の入力がそろうと、自動の役割を埋めて確定する") {
            test("一次卸が中継・ほかが中継で、小売店が 4 を保存すると、第 1 週を確定し、全役割の発注は 4") {
                val state = experienceSession(autoPolicy = AutoPlayerPolicy.PassThrough)
                val events = decideSession(state, saveDecision(Role.RETAILER, 4, actor = playerActor)).valid("保存")
                val committed = committedOf(events)
                committed.week shouldBe w(1)
                committed.commitKind shouldBe CommitKind.AUTO
                committed.decisions shouldBe same(4)
            }
            test("在庫を戻す役割は、週初の状態から発注を決める（在庫 12・受注 4 なら 4）") {
                val state = experienceSession()
                val events = decideSession(state, saveDecision(Role.RETAILER, 9, actor = playerActor)).valid("保存")
                committedOf(events).decisions shouldBe
                    decisions(factory = 4, distributor = 4, wholesaler = 4, retailer = 9)
            }
            test("自動の役割は、入力が無くても不足の役割に数えない") {
                sessionDataOf(experienceSession()).missingRoles() shouldBe listOf(Role.RETAILER)
            }
            test("自動の役割への代理入力は拒否する") {
                decideSession(experienceSession(), submitProxy(Role.FACTORY, 4)) shouldBe
                    SessionError.RoleIsAuto(Role.FACTORY).left()
            }
            test("体験のゲームは、手動の確定に変えられない") {
                decideSession(
                    experienceSession(),
                    SessionCommand.SetCommitMode(facilitatorActor, t0, CommitMode.MANUAL),
                ) shouldBe SessionError.ScenarioRequiresAutoCommit.left()
            }
        }
    })
