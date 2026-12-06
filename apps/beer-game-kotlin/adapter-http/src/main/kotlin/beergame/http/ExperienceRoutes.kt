package beergame.http

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.raise.zipOrAccumulate
import arrow.core.right
import beergame.application.CreateExperienceInput
import beergame.application.createExperience
import beergame.domain.AutoPlayerPolicy
import beergame.domain.Role
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/*
 * US7.1 の一人で体験の作成（B17。contracts/openapi.yaml の `createExperience`）。
 * 応答は、体験者の資格（Cookie）と、進行役の復帰コード（本文。一度だけ示す）を運ぶ。
 */

/** 体験者が選べる立場（一次卸は常に自動の中継。D12・BR-18）。契約の `Perspective`。 */
private val PERSPECTIVES = listOf(Role.RETAILER, Role.WHOLESALER, Role.FACTORY)

/** 自動の相手の進め方の名前と方針。契約の `AutoPlayerPolicy`。 */
private val POLICIES: Map<String, AutoPlayerPolicy> =
    mapOf(
        "PASS_THROUGH" to AutoPlayerPolicy.PassThrough,
        "RESTORE_INVENTORY" to AutoPlayerPolicy.RestoreInventory.DEFAULT,
    )

internal fun Route.experienceRoutes(deps: HttpDeps) {
    val ports = deps.ports
    post("/experiences") {
        call.operation("createExperience")
        call.command(deps, HttpStatusCode.Created, ::parseCreateExperience) { input, meta ->
            ports.createExperience(input, meta).map { outcome ->
                val facilitator = checkNotNull(outcome.facilitatorRecovery) { "進行役の復帰資格が発行されていない" }
                Reply(
                    outcome,
                    mapOf(
                        "gameId" to JsonPrimitive(outcome.gameId.value.toString()),
                        "facilitatorRecoveryCode" to JsonPrimitive(facilitator.raw),
                    ),
                    recoveryCookie = true,
                )
            }
        }
    }
}

internal fun parseCreateExperience(body: ByteArray): Either<Problem, CreateExperienceInput> =
    parseObject(body).flatMap { obj ->
        collect {
            zipOrAccumulate(
                ::combine,
                { obj.perspective().bind() },
                { obj.autoPolicy().bind() },
            ) { perspective, policy -> CreateExperienceInput(perspective, policy, DEFAULT_RETENTION_DAYS) }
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

private fun JsonObject.autoPolicy(): Either<FieldErrors, AutoPlayerPolicy> =
    string("autoPolicy").flatMap { text ->
        POLICIES[text]?.right()
            ?: single("autoPolicy", "ほかの立場の進め方は、中継（PASS_THROUGH）か在庫を戻す（RESTORE_INVENTORY）にしてください。").left()
    }
