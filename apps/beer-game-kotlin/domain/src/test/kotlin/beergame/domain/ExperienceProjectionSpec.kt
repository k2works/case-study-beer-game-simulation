package beergame.domain

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import java.util.UUID

private val scenario = ExperienceScenario.settings(ScenarioId.LOVERS_BEER)

private fun <E : DomainEvent> envelope(
    payload: E,
    stream: StreamType,
): EventEnvelope<DomainEvent> =
    EventEnvelope(
        UUID(0L, 1L),
        gid,
        stream,
        sv(1),
        1,
        ActorRef(ActorKind.ANONYMOUS, null),
        UUID(1L, 1L),
        UUID(2L, 1L),
        t0,
        payload,
    )

private fun overviewOf(
    event: DomainEvent,
    stream: StreamType,
): List<RowChange.Upsert> =
    Projections
        .project(envelope(event, stream))
        .filter { it.table == ProjectionTable.GAME_OVERVIEW }
        .filterIsInstance<RowChange.Upsert>()

private fun sessionStartedWith(autoRoles: Map<Role, AutoPlayerPolicy>): SessionEvent.SessionStarted =
    SessionEvent.SessionStarted(
        gid,
        scenario,
        RoleMap(emptySet(), emptySet(), emptySet(), setOf(pid(1))),
        KitPreset.initialStates(scenario.demand),
        CommitMode.AUTO,
        autoRoles,
    )

/** 体験（B17。US7.1）の投影: 種別 SCENARIO と、自動の役割（ゲームの概要の行）。 */
class ExperienceProjectionSpec :
    FunSpec({
        test("[US7.1/AC7.1.6] シナリオの GameCreated は、種別 SCENARIO・変更項目なしで投影する") {
            val overview = overviewOf(gameCreated(scenario), StreamType.GAME).single()
            overview.values[Column("settings_kind")] shouldBe Value.Text("SCENARIO")
            overview.values[Column("settings_changes")] shouldBe Value.Json("[]")
        }

        test("[US7.1/AC7.1.3] 自動の役割を持つ SessionStarted は、自動の役割と方針を、上流から下流の順に投影する") {
            val auto =
                mapOf(
                    Role.WHOLESALER to AutoPlayerPolicy.RestoreInventory.DEFAULT,
                    Role.DISTRIBUTOR to AutoPlayerPolicy.PassThrough,
                    Role.FACTORY to AutoPlayerPolicy.RestoreInventory.DEFAULT,
                )
            val overview = overviewOf(sessionStartedWith(auto), StreamType.SESSION).single()
            overview.values[Column("auto_roles")] shouldBe
                Value.Json(
                    "{\"FACTORY\":\"RESTORE_INVENTORY\",\"DISTRIBUTOR\":\"PASS_THROUGH\"," +
                        "\"WHOLESALER\":\"RESTORE_INVENTORY\"}",
                )
        }

        test("自動の役割が無い SessionStarted は、ゲームの概要を変えない（これまでのゲームの行は同じ）") {
            overviewOf(sessionStartedWith(emptyMap()), StreamType.SESSION).shouldBeEmpty()
        }

        test("[US7.2/AC7.2.1] シナリオの GameCreated は、作成の時点で一次卸だけを自動（中継）として投影する") {
            val overview = overviewOf(gameCreated(scenario), StreamType.GAME).single()
            overview.values[Column("auto_roles")] shouldBe Value.Json("{\"DISTRIBUTOR\":\"PASS_THROUGH\"}")
        }

        test("[US7.3/AC7.3.3] 手がかりを切ったシナリオの GameCreated だけ、story_cues に false を書く（既定は書かない）") {
            val off = overviewOf(gameCreated(scenario.copy(storyCues = false)), StreamType.GAME).single()
            val on = overviewOf(gameCreated(scenario), StreamType.GAME).single()
            off.values[Column("story_cues")] shouldBe Value.Bool(false)
            on.values.containsKey(Column("story_cues")) shouldBe false
        }

        test("シナリオでない GameCreated は、自動の役割を書かない") {
            overviewOf(gameCreated(), StreamType.GAME).single().values.containsKey(Column("auto_roles")) shouldBe false
        }

        test("[US7.2/AC7.2.6] RoleSwitchedToAuto は、切り替え後の自動の役割のすべてを投影する") {
            val switched =
                SessionEvent.RoleSwitchedToAuto(
                    Role.WHOLESALER,
                    AutoPlayerPolicy.PassThrough,
                    w(3),
                    mapOf(
                        Role.DISTRIBUTOR to AutoPlayerPolicy.PassThrough,
                        Role.WHOLESALER to AutoPlayerPolicy.PassThrough,
                    ),
                )
            overviewOf(switched, StreamType.SESSION).single().values[Column("auto_roles")] shouldBe
                Value.Json("{\"DISTRIBUTOR\":\"PASS_THROUGH\",\"WHOLESALER\":\"PASS_THROUGH\"}")
        }
    })
