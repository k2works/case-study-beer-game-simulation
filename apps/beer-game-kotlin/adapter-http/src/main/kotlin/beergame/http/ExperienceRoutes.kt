package beergame.http

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.raise.zipOrAccumulate
import arrow.core.right
import beergame.application.CommandOutcome
import beergame.application.CreateExperienceInput
import beergame.application.CreateExperienceRoomInput
import beergame.application.chooseRole
import beergame.application.createExperience
import beergame.application.createExperienceRoom
import beergame.application.switchRoleToAuto
import beergame.domain.AutoPlayerPolicy
import beergame.domain.ExperienceDisclosure
import beergame.domain.GameId
import beergame.domain.Role
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/*
 * 体験の作成（contracts/openapi.yaml の `createExperience`）。一人で体験（US7.1。B17）と、みんなで体験の部屋（US7.2。B18）。
 * みんなで体験の、参加者が自分で立場を選ぶ `chooseRole` と、作成者が立場を自動に切り替える `switchRoleToAuto` も、ここに置く。
 */

/** 体験者が選べる立場（一次卸は常に自動の中継。D12・BR-18）。契約の `Perspective`。 */
private val PERSPECTIVES = listOf(Role.RETAILER, Role.WHOLESALER, Role.FACTORY)

/** 自動の相手の進め方の名前と方針。契約の `AutoPlayerPolicy`。 */
private val POLICIES: Map<String, AutoPlayerPolicy> =
    mapOf(
        "PASS_THROUGH" to AutoPlayerPolicy.PassThrough,
        "RESTORE_INVENTORY" to AutoPlayerPolicy.RestoreInventory.DEFAULT,
    )

/** 体験の作成の要求。`mode` が `TOGETHER` ならみんなで体験の部屋、省略か `SOLO` なら一人で体験（B18）。 */
internal sealed interface ExperienceRequest {
    data class Solo(
        val input: CreateExperienceInput,
    ) : ExperienceRequest

    data class Together(
        val input: CreateExperienceRoomInput,
    ) : ExperienceRequest
}

internal fun Route.experienceRoutes(deps: HttpDeps) {
    val ports = deps.ports
    post("/experiences") {
        call.operation("createExperience")
        call.command(deps, HttpStatusCode.Created, ::parseCreateExperience) { request, meta ->
            when (request) {
                is ExperienceRequest.Solo -> ports.createExperience(request.input, meta).map(::soloReply)
                is ExperienceRequest.Together -> ports.createExperienceRoom(request.input, meta).map(::roomReply)
            }
        }
    }
    put("/games/{gameId}/my-role") {
        call.operation("chooseRole")
        call.withIds(call.gameIdParam("gameId")) { game ->
            call.command(deps, HttpStatusCode.OK, ::parseAssignRole) { role, meta ->
                ports.chooseRole(GameId(game), role, meta).reply()
            }
        }
    }
    post("/sessions/{sessionId}/roles/{role}/auto") {
        call.operation("switchRoleToAuto")
        val role = roleParam(call.parameters["role"])
        call.withIds(call.gameIdParam("sessionId").flatMap { id -> role.map { id to it } }) { (id, target) ->
            call.command(deps, HttpStatusCode.OK, { Unit.right() }) { _, meta ->
                ports.switchRoleToAuto(GameId(id), target, meta).reply()
            }
        }
    }
}

/** 一人で体験: 体験者の資格（Cookie）と、進行役の復帰コード（本文。一度だけ）。 */
private fun soloReply(outcome: CommandOutcome): Reply {
    val facilitator = checkNotNull(outcome.extra) { "進行役の復帰資格が発行されていない" }
    return Reply(
        outcome,
        mapOf(
            "gameId" to JsonPrimitive(outcome.gameId.value.toString()),
            "facilitatorRecoveryCode" to JsonPrimitive(facilitator.raw),
        ),
        recoveryCookie = true,
    )
}

/** みんなで体験: 作成者（進行役）の資格（Cookie）、進行役の復帰コードと、観戦用の招待コード（本文。どちらも一度だけ）。 */
private fun roomReply(outcome: CommandOutcome): Reply {
    val invitation = checkNotNull(outcome.extra) { "観戦用の招待が発行されていない" }
    val recovery = checkNotNull(outcome.recovery) { "進行役の復帰資格が発行されていない" }
    return Reply(
        outcome,
        mapOf(
            "gameId" to JsonPrimitive(outcome.gameId.value.toString()),
            "facilitatorRecoveryCode" to JsonPrimitive(recovery.raw),
            "invitationCode" to JsonPrimitive(invitation.raw),
            "invitationExpiresAt" to JsonPrimitive(invitation.expiresAt.toString()),
        ),
        recoveryCookie = true,
    )
}

internal fun parseCreateExperience(body: ByteArray): Either<Problem, ExperienceRequest> =
    parseObject(body).flatMap { obj ->
        collect {
            when (obj.mode().bind()) {
                MODE_TOGETHER -> {
                    zipOrAccumulate(
                        ::combine,
                        { obj.autoPolicy().bind() },
                        { obj.disclosure().bind() },
                        { obj.storyCues().bind() },
                    ) { policy, disclosure, cues ->
                        ExperienceRequest.Together(
                            CreateExperienceRoomInput(policy, DEFAULT_RETENTION_DAYS, disclosure, cues),
                        )
                    }
                }

                else -> {
                    zipOrAccumulate(
                        ::combine,
                        { obj.perspective().bind() },
                        { obj.autoPolicy().bind() },
                        { obj.noDisclosure().bind() },
                        { obj.storyCues().bind() },
                    ) { perspective, policy, _, cues ->
                        ExperienceRequest.Solo(CreateExperienceInput(perspective, policy, DEFAULT_RETENTION_DAYS, cues))
                    }
                }
            }
        }
    }

/** 物語の手がかりを示すか（B21）。省略・null は示す。真偽値以外は誤り。 */
private fun JsonObject.storyCues(): Either<FieldErrors, Boolean> =
    when (val value = this["storyCues"]) {
        null, is JsonNull -> {
            true.right()
        }

        else -> {
            (value as? JsonPrimitive)?.booleanOrNull?.right()
                ?: single("storyCues", "true か false で指定してください。").left()
        }
    }

private const val MODE_SOLO = "SOLO"
private const val MODE_TOGETHER = "TOGETHER"

private fun JsonObject.mode(): Either<FieldErrors, String> =
    optionalString("mode").flatMap { text ->
        when (text) {
            null, MODE_SOLO -> MODE_SOLO.right()
            MODE_TOGETHER -> MODE_TOGETHER.right()
            else -> single("mode", "遊び方は、一人で（SOLO）かみんなで（TOGETHER）にしてください。").left()
        }
    }

private fun JsonObject.perspective(): Either<FieldErrors, Role> =
    string("perspective").flatMap { text ->
        PERSPECTIVES.firstOrNull { it.name == text }?.right()
            ?: single(
                "perspective",
                "立場は、小売業者（RETAILER）・卸売業者（WHOLESALER）・ビール工場（FACTORY）から選んでください。",
            ).left()
    }

/** 観戦の公開範囲（B19。みんなで体験だけ）。省略時はチーム合計のみ。契約の `ExperienceDisclosure`。 */
private fun JsonObject.disclosure(): Either<FieldErrors, ExperienceDisclosure> =
    optionalString(DISCLOSURE).flatMap { text ->
        if (text == null) {
            ExperienceDisclosure.TEAM_TOTAL.right()
        } else {
            ExperienceDisclosure.entries.firstOrNull { it.name == text }?.right()
                ?: single(DISCLOSURE, "観戦の公開範囲は、チーム合計のみ（TEAM_TOTAL）か全立場を見せる（ALL_ROLES_LIVE）にしてください。").left()
        }
    }

/** 一人で体験には観戦が無いので、公開範囲を受け付けない（AC7.4.5）。 */
private fun JsonObject.noDisclosure(): Either<FieldErrors, Unit> =
    if (containsKey(DISCLOSURE)) {
        single(DISCLOSURE, "観戦の公開範囲は、みんなで体験（TOGETHER）のときだけ指定できます。").left()
    } else {
        Unit.right()
    }

private const val DISCLOSURE = "disclosure"

private fun JsonObject.autoPolicy(): Either<FieldErrors, AutoPlayerPolicy> =
    string("autoPolicy").flatMap { text ->
        POLICIES[text]?.right()
            ?: single("autoPolicy", "ほかの立場の進め方は、中継（PASS_THROUGH）か在庫を戻す（RESTORE_INVENTORY）にしてください。").left()
    }
