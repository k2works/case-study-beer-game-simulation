package beergame.domain

import arrow.core.left
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private val roomSettings: GameSettings =
    ExperienceScenario
        .settings(ScenarioId.LOVERS_BEER)
        .copy(autoPolicy = AutoPlayerPolicy.RestoreInventory.DEFAULT)

private fun createRoomCommand(actor: Actor = anonymousActor): GameCommand.CreateExperienceRoom =
    GameCommand.CreateExperienceRoom(
        actor = actor,
        at = t0,
        gameId = gid,
        joinCode = joinCode,
        autoPolicy = AutoPlayerPolicy.RestoreInventory.DEFAULT,
        retentionDays = retention,
        facilitatorCredentialExpiresAt = facilitatorExpiry,
        invitationId = iid(1),
        invitationExpiresAt = invitationExpiry,
    )

/** 部屋を作った直後の、ゲームのイベント。 */
private val roomCreatedEvents: List<GameEvent> =
    listOf(
        GameEvent.GameCreated(gid, joinCode, roomSettings, retention, facilitatorExpiry),
        GameEvent.AutoPlayerAssigned(Role.DISTRIBUTOR, AutoPlayerPolicy.PassThrough),
        GameEvent.ObserverInvited(iid(1), invitationExpiry),
    )

private fun roomWith(vararg chosen: Pair<Int, Role>): GameState =
    gameOf(
        *(
            roomCreatedEvents +
                chosen.flatMap { (n, role) -> listOf(participantJoined(n), roleAssigned(n, role)) }
        ).toTypedArray(),
    )

private fun chooseRole(
    n: Int,
    role: Role,
): GameCommand.ChooseRole = GameCommand.ChooseRole(participantActor(n), t0, role)

private fun startRoom(game: GameState): StartDecision =
    startGame(game, SessionState.NotStarted, StartGame(facilitatorActor, t0)).valid("部屋の開始")

/** 小売店に参加者 1、二次卸に参加者 2 がいる部屋を開始したセッション。 */
private fun twoPlayerSession(): SessionState =
    sessionOf(*startRoom(roomWith(1 to Role.RETAILER, 2 to Role.WHOLESALER)).session.toTypedArray())

private fun switchToAuto(
    role: Role,
    actor: Actor = facilitatorActor,
): SessionCommand.SwitchRoleToAuto = SessionCommand.SwitchRoleToAuto(actor, t0, role)

class ExperienceRoomSpec :
    FunSpec({
        context("[US7.2/AC7.2.1] みんなで体験する部屋を作る") {
            test("シナリオの設定で準備中のゲームを作り、一次卸だけを中継にし、観戦用の招待を同時に出す") {
                decideGame(GameState.NotCreated, createRoomCommand()) shouldBe roomCreatedEvents.right()
            }
            test("作った部屋は準備中で、ほかの立場の進め方を設定に残す") {
                val game = gameOf(*roomCreatedEvents.toTypedArray())
                game.shouldBeInstanceOf<GameState.Preparing>()
                gameDataOf(game).settings.autoPolicy shouldBe AutoPlayerPolicy.RestoreInventory.DEFAULT
                gameDataOf(game).autoRoles shouldBe mapOf(Role.DISTRIBUTOR to AutoPlayerPolicy.PassThrough)
            }
            test("作成済みのゲームには作れない") {
                decideGame(gameOf(gameCreated()), createRoomCommand()) shouldBe GameError.AlreadyCreated.left()
            }
            test("作成は匿名の操作者だけができる") {
                decideGame(GameState.NotCreated, createRoomCommand(facilitatorActor)) shouldBe
                    GameError.Forbidden("作成は匿名の操作者だけができる").left()
            }
            test("[B19/AC7.4.5] 観戦の公開範囲を省くと、チーム合計のみ（既定）") {
                gameDataOf(gameOf(*roomCreatedEvents.toTypedArray())).settings.disclosure shouldBe
                    DisclosurePolicy.TEAM_TOTAL
            }
            test("[B19/AC7.4.5] 観戦の公開範囲「全立場を見せる」は、作成時の設定に残り、開始後も変わらない") {
                val events =
                    decideGame(
                        GameState.NotCreated,
                        createRoomCommand().copy(disclosure = ExperienceDisclosure.ALL_ROLES_LIVE),
                    ).valid("全立場を見せる部屋の作成")
                val roomEvents = events + participantJoined(1) + roleAssigned(1, Role.RETAILER)
                val room = gameOf(*roomEvents.toTypedArray())
                gameDataOf(room).settings.disclosure shouldBe DisclosurePolicy.ALL_ROLES_LIVE
                val started = gameOf(*(roomEvents + startRoom(room).game).toTypedArray())
                started.shouldBeInstanceOf<GameState.Started>()
                gameDataOf(started).settings.disclosure shouldBe DisclosurePolicy.ALL_ROLES_LIVE
            }
            test("[B19] 体験の公開範囲は、チーム合計のみと全立場を見せるの 2 つだけ（「なし」は選べない）") {
                ExperienceDisclosure.entries.map { it.policy } shouldBe
                    listOf(DisclosurePolicy.TEAM_TOTAL, DisclosurePolicy.ALL_ROLES_LIVE)
            }
        }

        context("[US7.2/AC7.2.1] 参加者が自分で立場を選ぶ") {
            test("参加者は、小売業者・卸売業者・ビール工場から選べる") {
                val game = gameOf(*(roomCreatedEvents + participantJoined(1)).toTypedArray())
                decideGame(game, chooseRole(1, Role.WHOLESALER)) shouldBe
                    listOf<GameEvent>(roleAssigned(1, Role.WHOLESALER)).right()
            }
            test("選び直すと、前の立場を外して新しい立場に付け替える") {
                decideGame(roomWith(1 to Role.RETAILER), chooseRole(1, Role.FACTORY)) shouldBe
                    listOf(roleUnassigned(1, Role.RETAILER), roleAssigned(1, Role.FACTORY)).right()
            }
            test("同じ立場を選び直しても、変化はない") {
                decideGame(roomWith(1 to Role.RETAILER), chooseRole(1, Role.RETAILER)) shouldBe
                    emptyList<GameEvent>().right()
            }
            test("一次卸は選べない") {
                val game = gameOf(*(roomCreatedEvents + participantJoined(1)).toTypedArray())
                decideGame(game, chooseRole(1, Role.DISTRIBUTOR)) shouldBe
                    GameError.RoleNotPlayableInScenario(Role.DISTRIBUTOR).left()
            }
            test("体験でないゲームでは、参加者は自分で選べない") {
                val game = gameOf(gameCreated(), participantJoined(1))
                decideGame(game, chooseRole(1, Role.RETAILER)) shouldBe
                    GameError.Forbidden("体験のゲームの参加者だけが、自分で立場を選べる").left()
            }
            test("このゲームの参加者でない人は選べない") {
                decideGame(roomWith(), chooseRole(9, Role.RETAILER)) shouldBe
                    GameError.Forbidden("体験のゲームの参加者だけが、自分で立場を選べる").left()
            }
            test("進行役は、自分で選ぶ操作は使えない") {
                decideGame(roomWith(), GameCommand.ChooseRole(facilitatorActor, t0, Role.RETAILER)) shouldBe
                    GameError.Forbidden("体験のゲームの参加者だけが、自分で立場を選べる").left()
            }
            test("開始後は選べない") {
                val started =
                    gameOf(*(roomCreatedEvents + participantJoined(1) + roleAssigned(1, Role.RETAILER)).toTypedArray())
                        .let { game -> startRoom(game).game.fold(game, ::evolveGame) }
                decideGame(started, chooseRole(1, Role.FACTORY)) shouldBe GameError.NotPreparing.left()
            }
            test("進行役の割り当てでも、体験のゲームでは一次卸を拒否する") {
                val game = gameOf(*(roomCreatedEvents + participantJoined(1)).toTypedArray())
                decideGame(game, assignRole(1, Role.DISTRIBUTOR)) shouldBe
                    GameError.RoleNotPlayableInScenario(Role.DISTRIBUTOR).left()
            }
        }

        context("[US7.2/AC7.2.2] 開始すると、人のいない立場は自動プレイヤーになる") {
            test("人のいない工場を、設定の進め方で自動にし、開始する") {
                val decision = startRoom(roomWith(1 to Role.RETAILER, 2 to Role.WHOLESALER))
                decision.game shouldBe
                    listOf(
                        GameEvent.AutoPlayerAssigned(Role.FACTORY, AutoPlayerPolicy.RestoreInventory.DEFAULT),
                        GameEvent.GameStarted(gid),
                    )
                val started = decision.session.single()
                started.shouldBeInstanceOf<SessionEvent.SessionStarted>()
                started.autoRoles shouldBe
                    mapOf(
                        Role.FACTORY to AutoPlayerPolicy.RestoreInventory.DEFAULT,
                        Role.DISTRIBUTOR to AutoPlayerPolicy.PassThrough,
                    )
            }
            test("3 つの立場に人がいれば、自動は一次卸だけ") {
                startRoom(roomWith(1 to Role.RETAILER, 2 to Role.WHOLESALER, 3 to Role.FACTORY)).game shouldBe
                    listOf<GameEvent>(GameEvent.GameStarted(gid))
            }
            test("進め方が設定に無い部屋（旧いイベント）は、在庫を戻すを使う") {
                val legacy =
                    gameOf(
                        GameEvent.GameCreated(
                            gid,
                            joinCode,
                            roomSettings.copy(autoPolicy = null),
                            retention,
                            facilitatorExpiry,
                        ),
                        GameEvent.AutoPlayerAssigned(Role.DISTRIBUTOR, AutoPlayerPolicy.PassThrough),
                        participantJoined(1),
                        roleAssigned(1, Role.FACTORY),
                    )
                startRoom(legacy).game.first() shouldBe
                    GameEvent.AutoPlayerAssigned(Role.WHOLESALER, AutoPlayerPolicy.RestoreInventory.DEFAULT)
            }
            test("人の立場が 1 つも無ければ、開始を拒否する") {
                startGame(roomWith(), SessionState.NotStarted, StartGame(facilitatorActor, t0)) shouldBe
                    GameError.NoHumanRoleInExperience.left()
            }
            test("体験でないゲームの開始条件は、これまでどおり") {
                startGame(gameOf(gameCreated()), SessionState.NotStarted, StartGame(facilitatorActor, t0)) shouldBe
                    GameError.StartConditionNotMet(Role.entries).left()
            }
        }

        context("[US7.2/AC7.2.3] 人の立場の入力がそろったときだけ確定する") {
            test("小売店だけの入力では確定せず、待っているのは二次卸") {
                val state = twoPlayerSession()
                val events =
                    decideSession(
                        state,
                        saveDecision(Role.RETAILER, 6, actor = participantActor(1)),
                    ).valid("保存")
                events.none { it is SessionEvent.WeekCommitted } shouldBe true
                sessionDataOf(events.fold(state, ::evolveSession)).missingRoles() shouldBe listOf(Role.WHOLESALER)
            }
            test("二次卸もそろうと、自動の役割を埋めて確定する") {
                val state =
                    decideSession(twoPlayerSession(), saveDecision(Role.RETAILER, 6, actor = participantActor(1)))
                        .valid("小売店の保存")
                        .fold(twoPlayerSession(), ::evolveSession)
                val events =
                    decideSession(
                        state,
                        saveDecision(Role.WHOLESALER, 7, actor = participantActor(2)),
                    ).valid("保存")
                committedOf(events).decisions shouldBe
                    decisions(factory = 4, distributor = 4, wholesaler = 7, retailer = 6)
            }
        }

        context("[US7.2/AC7.2.6] 作成者は、人の立場を自動に切り替えられる") {
            test("切り替えると、その週からの自動の役割に加わる") {
                decideSession(twoPlayerSession(), switchToAuto(Role.WHOLESALER)) shouldBe
                    listOf<SessionEvent>(
                        SessionEvent.RoleSwitchedToAuto(
                            Role.WHOLESALER,
                            AutoPlayerPolicy.RestoreInventory.DEFAULT,
                            w(1),
                            mapOf(
                                Role.FACTORY to AutoPlayerPolicy.RestoreInventory.DEFAULT,
                                Role.DISTRIBUTOR to AutoPlayerPolicy.PassThrough,
                                Role.WHOLESALER to AutoPlayerPolicy.RestoreInventory.DEFAULT,
                            ),
                        ),
                    ).right()
            }
            test("残りの人の入力がそろっていれば、同じ追記で確定する") {
                val saved =
                    decideSession(twoPlayerSession(), saveDecision(Role.RETAILER, 6, actor = participantActor(1)))
                        .valid("小売店の保存")
                        .fold(twoPlayerSession(), ::evolveSession)
                val events = decideSession(saved, switchToAuto(Role.WHOLESALER)).valid("切り替え")
                committedOf(events).decisions shouldBe
                    decisions(factory = 4, distributor = 4, wholesaler = 4, retailer = 6)
            }
            test("切り替える前に入力した値は使わず、自動の発注を使う") {
                val state =
                    decideSession(twoPlayerSession(), saveDecision(Role.WHOLESALER, 50, actor = participantActor(2)))
                        .valid("二次卸の保存")
                        .fold(twoPlayerSession(), ::evolveSession)
                        .let { s ->
                            decideSession(s, switchToAuto(Role.WHOLESALER)).valid("切り替え").fold(s, ::evolveSession)
                        }
                val events =
                    decideSession(
                        state,
                        saveDecision(Role.RETAILER, 6, actor = participantActor(1)),
                    ).valid("保存")
                committedOf(events).decisions[Role.WHOLESALER] shouldBe q(4)
            }
            test("切り替えた役割の参加者は、以後は入力できない") {
                val state =
                    twoPlayerSession().let { s ->
                        decideSession(s, switchToAuto(Role.WHOLESALER)).valid("切り替え").fold(s, ::evolveSession)
                    }
                decideSession(state, saveDecision(Role.WHOLESALER, 7, actor = participantActor(2))) shouldBe
                    SessionError.RoleIsAuto(Role.WHOLESALER).left()
            }
            test("一時停止中でも切り替えられる") {
                val paused =
                    twoPlayerSession().let { s ->
                        decideSession(s, pauseSession()).valid("停止").fold(s, ::evolveSession)
                    }
                decideSession(paused, switchToAuto(Role.WHOLESALER)).isRight() shouldBe true
            }
            test("参加者は切り替えられない") {
                decideSession(twoPlayerSession(), switchToAuto(Role.WHOLESALER, participantActor(1))) shouldBe
                    SessionError.Forbidden("自動への切り替えは進行役だけができる").left()
            }
            test("すでに自動の役割は切り替えられない") {
                decideSession(twoPlayerSession(), switchToAuto(Role.FACTORY)) shouldBe
                    SessionError.RoleIsAuto(Role.FACTORY).left()
            }
            test("体験でないゲームでは切り替えられない") {
                val kit =
                    sessionOf(
                        *startGame(
                            fullyAssignedGame(),
                            SessionState.NotStarted,
                            StartGame(facilitatorActor, t0),
                        ).valid("開始").session.toTypedArray(),
                    )
                decideSession(kit, switchToAuto(Role.WHOLESALER)) shouldBe
                    SessionError.Forbidden("自動への切り替えは体験のゲームだけができる").left()
            }
            test("最後の人の立場は切り替えられない（人のいない体験は進まないため）") {
                val state = sessionOf(*startRoom(roomWith(1 to Role.RETAILER)).session.toTypedArray())
                decideSession(state, switchToAuto(Role.RETAILER)) shouldBe SessionError.LastHumanRole.left()
            }
        }
    })

private fun <A> A.right() = arrow.core.Either.Right(this)
