package beergame.application

import arrow.core.Either
import arrow.core.raise.either
import beergame.domain.Actor
import beergame.domain.AutoPlayerPolicy
import beergame.domain.CreateExperience
import beergame.domain.DisplayName
import beergame.domain.GameId
import beergame.domain.JoinCode
import beergame.domain.ParticipantId
import beergame.domain.RetentionDays
import beergame.domain.Role
import java.time.Duration

/*
 * US7.1 の一人で体験の作成（B17）。作成・参加・割り当て・開始を 1 つのコマンドで行い、game と session の両方へ一度に追記する。
 * 業務ルール（立場の制約、シナリオの値、自動プレイヤーの割り当て）は domain の createExperience にある。
 */

/** 一人で体験の作成の入力。[perspective] は体験者が受け持つ役割、[autoPolicy] はほかの役割（一次卸を除く）の進め方。 */
data class CreateExperienceInput(
    val perspective: Role,
    val autoPolicy: AutoPlayerPolicy,
    val retentionDays: Int,
    /** 物語の手がかりを示すか（B21。既定は示す）。 */
    val storyCues: Boolean = true,
)

/** 体験者の表示名（入力させない。ロビーや観察で、進行役の画面に出る名前）。 */
const val EXPERIENCE_PLAYER_NAME = "体験者"

/**
 * 一人で体験を始める。体験者の資格（ブラウザセッションと復帰資格）と、進行役の復帰資格を発行する。
 * 進行役の復帰資格は応答で一度だけ示し、体験者が進行役の操作（停止・観察の招待など）を使うときに、復帰で使う。
 */
suspend fun Ports.createExperience(
    input: CreateExperienceInput,
    meta: RequestMeta,
): Either<AppFailure, CommandOutcome> =
    either {
        val retention =
            RetentionDays
                .of(input.retentionDays)
                .nel()
                .mapLeft(AppFailure::Invalid)
                .bind()
        val gameId = GameId(newId())
        val joinCode = JoinCode.of(newJoinCode()).mapLeft { generated("参加コード", it) }.bind()
        val playerName = DisplayName.of(EXPERIENCE_PLAYER_NAME).mapLeft { generated("表示名", it) }.bind()
        val participantId = ParticipantId(newId())
        val player = issuance(CredentialKind.PARTICIPANT_RECOVERY, Actor.Participant(participantId).toRef())
        val facilitator = issue(CredentialKind.FACILITATOR, Actor.Facilitator(gameId).toRef())
        val body =
            "experience|${input.perspective.name}|${input.autoPolicy}|${input.retentionDays}" +
                cuesBody(input.storyCues)
        val request =
            CommandRequest(
                Operation(gameId, IdempotencyKey.CREATE_SCOPE, body),
                Auth.ANONYMOUS,
                STATUS_CREATED,
                meta,
                issued = { player.session.credential },
                recovery = { _, _ -> player.recovery.credential },
            )
        runCommand(request, { facilitator.credential }) { tx, ctx ->
            val command =
                CreateExperience(
                    ctx.actor,
                    ctx.at,
                    gameId,
                    joinCode,
                    participantId,
                    input.perspective,
                    input.autoPolicy,
                    retention,
                    facilitatorCredentialExpiresAt = ctx.at.plus(Duration.ofDays(retention.value.toLong())),
                    participantCredentialExpiresAt = ctx.at.plus(settings.participantCredentialTtl),
                    storyCues = input.storyCues,
                )
            applyExperience(tx, ctx, command) {
                experienceWrites(command, playerName, player, facilitator, settings.sessionTtl)
            }
        }.bind()
    }
