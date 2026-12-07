package beergame.persistence

import arrow.core.Either
import arrow.core.raise.either
import beergame.domain.DomainEvent
import beergame.domain.Role
import beergame.domain.SessionEvent

/*
 * 体験の途中から自動に切り替えた事実（RoleSwitchedToAuto。B18）の、DTO との相互の変換。
 * 切り替えた後の自動の役割の全体（autoRoles）も持つ（投影が他の行を読まずに auto_roles を書けるように）。
 */

internal fun SessionEvent.RoleSwitchedToAuto.toDto(): RoleSwitchedToAutoDto =
    RoleSwitchedToAutoDto(role.name, policy.toDto(), fromWeek.value, autoRoles.toDto())

internal fun RoleSwitchedToAutoDto.toRoleSwitchedToAuto(): Either<String, DomainEvent> =
    either {
        SessionEvent.RoleSwitchedToAuto(
            enumOf<Role>(role, "役割").bind(),
            policy.toPolicy().bind(),
            week(fromWeek).bind(),
            autoRoles.associate { enumOf<Role>(it.role, "役割").bind() to it.policy.toPolicy().bind() },
        )
    }
