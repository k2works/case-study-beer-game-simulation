package beergame.domain

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure

/*
 * みんなで体験（US7.2。B18）。部屋（準備中の体験のゲーム）を作り、参加者が自分で立場を選び、開始時に人のいない立場を自動にする。
 * 一次卸は、部屋を作った時点から常に自動の中継（BR-18）。
 */

private const val CHOOSE_ROLE_FORBIDDEN = "体験のゲームの参加者だけが、自分で立場を選べる"

/** 人が受け持てない役割（一次卸。BR-18）。 */
internal val RELAY_ROLE: Role = Role.DISTRIBUTOR

/** 体験のゲームで、人が受け持てない役割（一次卸）を割り当てようとしたら拒否する。体験でないゲームは制限しない。 */
internal fun Raise<GameError>.ensurePlayable(
    data: GameData,
    role: Role,
) {
    ensure(data.settings.scenario == null || role != RELAY_ROLE) { GameError.RoleNotPlayableInScenario(role) }
}

/** 部屋を作る。判定順: 作成済み → 操作者（匿名だけ）。 */
internal fun decideCreateRoom(
    state: GameState,
    command: GameCommand.CreateExperienceRoom,
): Either<GameError, List<GameEvent>> =
    either {
        ensure(state is GameState.NotCreated) { GameError.AlreadyCreated }
        ensure(command.actor is Actor.Anonymous) { GameError.Forbidden("作成は匿名の操作者だけができる") }
        val settings =
            ExperienceScenario
                .settings(command.scenario)
                .copy(
                    autoPolicy = command.autoPolicy,
                    disclosure = command.disclosure.policy,
                    storyCues = command.storyCues,
                )
        listOf(
            GameEvent.GameCreated(
                command.gameId,
                command.joinCode,
                settings,
                command.retentionDays,
                command.facilitatorCredentialExpiresAt,
            ),
            GameEvent.AutoPlayerAssigned(RELAY_ROLE, AutoPlayerPolicy.PassThrough),
            GameEvent.ObserverInvited(command.invitationId, command.invitationExpiresAt),
        )
    }

/** 参加者が自分で立場を選ぶ。判定順: 準備中 → 体験のゲームの参加者本人 → 選べる立場。 */
internal fun decideChooseRole(
    state: GameState,
    command: GameCommand.ChooseRole,
): Either<GameError, List<GameEvent>> =
    either {
        val data = state.dataOrNull() ?: raise(GameError.NotPreparing)
        val participantId = (command.actor as? Actor.Participant)?.id
        val entry = participantId?.let { data.participants[it] }
        ensure(data.settings.scenario != null && participantId != null && entry != null) {
            GameError.Forbidden(CHOOSE_ROLE_FORBIDDEN)
        }
        ensure(state is GameState.Preparing) { GameError.NotPreparing }
        ensurePlayable(data, command.role)
        reassignEvents(participantId, entry.role, command.role)
    }

/**
 * みんなで体験の開始で、人のいない立場ごとに自動プレイヤーを割り当てる（AC7.2.2）。人の立場が無ければ拒否する。
 * 体験でないゲーム、一人の体験（作成時に開始済み）は対象にしない（空のリストを返す）。
 */
internal fun Raise<GameError>.autoAssignmentsAtStart(data: GameData): List<GameEvent.AutoPlayerAssigned> {
    if (data.settings.scenario == null) return emptyList()
    val assignments = data.roleAssignments()
    val vacant = Role.entries.filter { assignments[it].isEmpty() && it !in data.autoRoles }
    ensure(Role.entries.any { assignments[it].isNotEmpty() }) { GameError.NoHumanRoleInExperience }
    val policy = data.settings.autoPolicy ?: AutoPlayerPolicy.RestoreInventory.DEFAULT
    return vacant.map { GameEvent.AutoPlayerAssigned(it, policy) }
}

/** 準備中の割り当ての事実（進行役の割り当てと、体験の参加者が自分で選ぶ立場で共有する）。同じ役割なら変化なし、未割当てなら割り当て、別の役割なら付け替え（2 イベント）。 */
internal fun reassignEvents(
    participantId: ParticipantId,
    previous: Role?,
    role: Role,
): List<GameEvent> =
    when (previous) {
        role -> emptyList()
        null -> listOf(GameEvent.RoleAssigned(participantId, role))
        else -> listOf(GameEvent.RoleUnassigned(participantId, previous), GameEvent.RoleAssigned(participantId, role))
    }
