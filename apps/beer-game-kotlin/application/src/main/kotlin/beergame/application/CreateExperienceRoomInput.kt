package beergame.application

import arrow.core.Either
import arrow.core.raise.either
import beergame.domain.Actor
import beergame.domain.AutoPlayerPolicy
import beergame.domain.ExperienceDisclosure
import beergame.domain.GameCommand
import beergame.domain.GameId
import beergame.domain.InvitationId
import beergame.domain.JoinCode
import beergame.domain.RetentionDays
import beergame.domain.Role
import beergame.domain.SessionCommand
import java.time.Duration
import java.time.Instant

/*
 * US7.2 のみんなで体験（B18）。部屋の作成、参加者が自分で立場を選ぶこと、作成者による自動への切り替え。
 * 業務ルール（一次卸を選べない、開始時の自動の割り当て、最後の人の立場は切り替えない）は domain の ExperienceRoom・SessionCommit にある。
 */

/**
 * みんなで体験の部屋の作成の入力。[autoPolicy] は、開始時に人のいない立場（一次卸を除く）の進め方。
 * [disclosure] は観戦の公開範囲（B19。AC7.4.5）。作成時にだけ決まる。
 */
data class CreateExperienceRoomInput(
    val autoPolicy: AutoPlayerPolicy,
    val retentionDays: Int,
    val disclosure: ExperienceDisclosure = ExperienceDisclosure.TEAM_TOTAL,
    /** 物語の手がかりを示すか（B21。既定は示す）。 */
    val storyCues: Boolean = true,
)

/**
 * 部屋を作る。作成者には進行役の資格（ブラウザセッションと復帰資格）を発行し、観戦用の招待を同時に発行する。
 * 招待コードは応答で一度だけ示す（[CommandOutcome.extra]）。参加コードは、進行役のゲームの状態とロビーで読める。
 */
suspend fun Ports.createExperienceRoom(
    input: CreateExperienceRoomInput,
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
        val facilitator = issuance(CredentialKind.FACILITATOR, Actor.Facilitator(gameId).toRef())
        val invitationId = InvitationId(newId())
        val invitation = settings.credentialKeys.mint(newJoinCode())
        val body =
            "experience-room|${input.autoPolicy}|${input.retentionDays}|${input.disclosure}" + cuesBody(input.storyCues)
        val request =
            CommandRequest(
                Operation(gameId, IdempotencyKey.CREATE_SCOPE, body),
                Auth.ANONYMOUS,
                STATUS_CREATED,
                meta,
                issued = { facilitator.session.credential },
                recovery = { _, _ -> facilitator.recovery.credential },
            )
        val invitationOf = { at: Instant ->
            invitationCredential(invitation, gameId, invitationId, at.plus(settings.observerInvitationTtl))
        }
        runCommand(request, invitationOf) { tx, ctx ->
            val invitationExpiresAt = ctx.at.plus(settings.observerInvitationTtl)
            val command =
                GameCommand.CreateExperienceRoom(
                    ctx.actor,
                    ctx.at,
                    gameId,
                    joinCode,
                    input.autoPolicy,
                    retention,
                    facilitatorCredentialExpiresAt = ctx.at.plus(Duration.ofDays(retention.value.toLong())),
                    invitationId = invitationId,
                    invitationExpiresAt = invitationExpiresAt,
                    disclosure = input.disclosure,
                    storyCues = input.storyCues,
                )
            applySingle(tx, ctx, gameStream, command) {
                peripheralWrites(gameId, command, facilitator, settings.sessionTtl, ctx.at) +
                    PeripheralWrite.IssueRecoveryRow(
                        gameId,
                        invitation.digest,
                        CredentialKind.OBSERVER_INVITATION,
                        invitationId.value,
                        invitation.keyVersion,
                        ctx.at,
                        invitationExpiresAt,
                    )
            }
        }.bind()
    }

/** 体験のゲームの参加者が、準備中に自分の立場を選ぶ（AC7.2.1。game ストリームだけ）。 */
suspend fun Ports.chooseRole(
    gameId: GameId,
    role: Role,
    meta: RequestMeta,
): Either<AppFailure, CommandOutcome> {
    val operation = Operation(gameId, "choose-role", "choose-role|${role.name}")
    val request = CommandRequest(operation, Auth.REQUIRED, STATUS_OK, meta)
    return runCommand(request) { tx, ctx ->
        applySingle(tx, ctx, gameStream, GameCommand.ChooseRole(ctx.actor, ctx.at, role))
    }
}

/** 作成者（進行役）が、人の立場を、その週から自動プレイヤーに切り替える（AC7.2.6。session ストリームだけ）。 */
suspend fun Ports.switchRoleToAuto(
    gameId: GameId,
    role: Role,
    meta: RequestMeta,
): Either<AppFailure, CommandOutcome> {
    val operation = Operation(gameId, "switch-auto:${role.name}", "switch-auto|${role.name}")
    val request = CommandRequest(operation, Auth.REQUIRED, STATUS_OK, meta)
    return runCommand(request) { tx, ctx ->
        applySingle(tx, ctx, sessionStream, SessionCommand.SwitchRoleToAuto(ctx.actor, ctx.at, role))
    }
}
