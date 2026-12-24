package beergame.persistence

import arrow.core.Either
import beergame.domain.AutoPlayerPolicy
import beergame.domain.CommitMode
import beergame.domain.ExperienceScenario
import beergame.domain.GameEvent
import beergame.domain.GameId
import beergame.domain.JoinCode
import beergame.domain.KitPreset
import beergame.domain.ParticipantId
import beergame.domain.RetentionDays
import beergame.domain.Role
import beergame.domain.RoleMap
import beergame.domain.ScenarioId
import beergame.domain.SessionEvent
import beergame.domain.Week
import io.kotest.assertions.fail
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.Instant
import java.util.UUID

private val GAME = GameId(UUID.fromString("00000000-0000-0000-0000-00000000abcd"))
private val PLAYER = ParticipantId(UUID.fromString("00000000-0000-0000-0000-000000000001"))
private val EXPIRES = Instant.parse("2026-12-01T09:00:00Z")
private val SCENARIO = ExperienceScenario.settings(ScenarioId.LOVERS_BEER)
private val AUTO_ROLES =
    mapOf(
        Role.WHOLESALER to AutoPlayerPolicy.RestoreInventory.DEFAULT,
        Role.FACTORY to AutoPlayerPolicy.RestoreInventory.DEFAULT,
        Role.DISTRIBUTOR to AutoPlayerPolicy.PassThrough,
    )

private fun gameCreated(): GameEvent.GameCreated =
    GameEvent.GameCreated(
        GAME,
        JoinCode.of("K7M2Q9XW").getOrNull() ?: fail("参加コード"),
        SCENARIO,
        RetentionDays.of(90).getOrNull() ?: fail("保持期間"),
        EXPIRES,
    )

private fun sessionStarted(): SessionEvent.SessionStarted =
    SessionEvent.SessionStarted(
        GAME,
        SCENARIO,
        RoleMap(emptySet(), emptySet(), emptySet(), setOf(PLAYER)),
        KitPreset.initialStates(SCENARIO.demand),
        CommitMode.AUTO,
        AUTO_ROLES,
    )

private const val RESTORE_JSON = """{"kind":"RESTORE_INVENTORY","target":12,"adjustPercent":50}"""

private fun roundTrip(event: beergame.domain.DomainEvent): Either<String, beergame.domain.DomainEvent> =
    EventCodec.encode(event).let { EventCodec.decode(it.eventType, it.schemaVersion, it.payloadJson) }

/** 体験（B17。US7.1）で足した項目の符号化。旧いイベント（項目が無い）の読み取りは、golden（EventGoldenSpec）が守る。 */
class ExperienceEventCodecSpec :
    FunSpec({
        test("[B17] シナリオの GameCreated を変換して戻すと、元と等しい。設定に scenario を書く") {
            EventCodec.encode(gameCreated()).payloadJson shouldContain """"scenario":"LOVERS_BEER""""
            roundTrip(gameCreated()) shouldBe Either.Right(gameCreated())
        }

        test("[B17] 自動の役割を持つ SessionStarted を変換して戻すと、元と等しい。自動の役割は上流から下流の順に書く") {
            EventCodec.encode(sessionStarted()).payloadJson shouldContain
                """"autoRoles":[{"role":"FACTORY","policy":$RESTORE_JSON},""" +
                """{"role":"DISTRIBUTOR","policy":{"kind":"PASS_THROUGH"}},""" +
                """{"role":"WHOLESALER","policy":$RESTORE_JSON}]"""
            roundTrip(sessionStarted()) shouldBe Either.Right(sessionStarted())
        }

        test("[B17] 中継の AutoPlayerAssigned を変換して戻すと、元と等しい") {
            val event = GameEvent.AutoPlayerAssigned(Role.DISTRIBUTOR, AutoPlayerPolicy.PassThrough)
            EventCodec.encode(event).payloadJson shouldBe """{"role":"DISTRIBUTOR","policy":{"kind":"PASS_THROUGH"}}"""
            roundTrip(event) shouldBe Either.Right(event)
        }

        test("[B18] 部屋の GameCreated は、設定に autoPolicy を書き、変換して戻すと元と等しい（一人で体験は書かない）") {
            val room = gameCreated().copy(settings = SCENARIO.copy(autoPolicy = AutoPlayerPolicy.PassThrough))
            EventCodec.encode(room).payloadJson shouldContain """"autoPolicy":{"kind":"PASS_THROUGH"}"""
            EventCodec.encode(gameCreated()).payloadJson shouldNotContain "autoPolicy"
            roundTrip(room) shouldBe Either.Right(room)
        }

        test("[B18] RoleSwitchedToAuto を変換して戻すと、元と等しい。切り替えた後の自動の役割の全体を書く") {
            val event =
                SessionEvent.RoleSwitchedToAuto(
                    Role.WHOLESALER,
                    AutoPlayerPolicy.RestoreInventory.DEFAULT,
                    Week.of(3).getOrNull() ?: fail("週"),
                    mapOf(
                        Role.DISTRIBUTOR to AutoPlayerPolicy.PassThrough,
                        Role.WHOLESALER to AutoPlayerPolicy.RestoreInventory.DEFAULT,
                    ),
                )
            EventCodec.encode(event).payloadJson shouldBe
                """{"role":"WHOLESALER","policy":$RESTORE_JSON,"fromWeek":3,""" +
                """"autoRoles":[{"role":"DISTRIBUTOR","policy":{"kind":"PASS_THROUGH"}},""" +
                """{"role":"WHOLESALER","policy":$RESTORE_JSON}]}"""
            roundTrip(event) shouldBe Either.Right(event)
            EventCodec
                .decode(
                    "RoleSwitchedToAuto",
                    1,
                    """{"role":"WHOLESALER","policy":$RESTORE_JSON,"fromWeek":0,"autoRoles":[]}""",
                ).shouldBeInstanceOf<Either.Left<String>>()
        }

        test("[B17] 方針の種別・値・役割・シナリオが不正なら、復号できず Left") {
            listOf(
                "AutoPlayerAssigned" to """{"role":"FACTORY","policy":{"kind":"RANDOM"}}""",
                "AutoPlayerAssigned" to """{"role":"FACTORY","policy":{"kind":"RESTORE_INVENTORY"}}""",
                "AutoPlayerAssigned" to
                    """{"role":"FACTORY","policy":{"kind":"RESTORE_INVENTORY","target":-1,"adjustPercent":50}}""",
                "AutoPlayerAssigned" to """{"role":"BREWER","policy":{"kind":"PASS_THROUGH"}}""",
                "GameStarted" to """{"gameId":"not-a-uuid"}""",
            ).forEach { (type, json) -> EventCodec.decode(type, 1, json).shouldBeInstanceOf<Either.Left<String>>() }
            val unknownScenario =
                EventCodec.encode(gameCreated()).payloadJson.replace("LOVERS_BEER", "UNKNOWN_SCENARIO")
            EventCodec.decode("GameCreated", 1, unknownScenario).shouldBeInstanceOf<Either.Left<String>>()
        }
    })
