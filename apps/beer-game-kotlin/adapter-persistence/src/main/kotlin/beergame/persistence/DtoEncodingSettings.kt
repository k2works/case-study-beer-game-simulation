package beergame.persistence

import beergame.domain.AutoPlayerPolicy
import beergame.domain.DisclosurePolicy
import beergame.domain.GameEvent
import beergame.domain.GameSettings
import beergame.domain.KitPreset
import beergame.domain.Role

// ドメインの設定と、設定を運ぶイベント（GameCreated）・自動の割り当て（B17）-> DTO（イベントの JSON）。

internal fun GameSettings.toDto() =
    SettingsDto(
        finalWeek.value,
        demand.asInts(),
        costPolicy.holding.minor,
        costPolicy.backlog.minor,
        commitMode.name,
        conditionsDto(),
        scenario?.name,
        autoPolicy?.toDto(),
        storyCues.takeIf { !it },
    )

internal fun AutoPlayerPolicy.toDto(): AutoPlayerPolicyDto =
    when (this) {
        is AutoPlayerPolicy.PassThrough -> AutoPlayerPolicyDto("PASS_THROUGH")
        is AutoPlayerPolicy.RestoreInventory -> AutoPlayerPolicyDto("RESTORE_INVENTORY", target.value, adjustPercent)
    }

/** 自動の役割を、上流から下流の順に並べる（同じ事実は同じ JSON になる）。 */
internal fun Map<Role, AutoPlayerPolicy>.toDto(): List<AutoRoleDto> =
    Role.entries.mapNotNull { role -> this[role]?.let { AutoRoleDto(role.name, it.toDto()) } }

/** 初期条件・遅延・公開範囲がキットの値のままなら null（イベントに書かない）。 */
private fun GameSettings.conditionsDto(): ConditionsDto? =
    if (initial == KitPreset.initialConditions && delays == KitPreset.delays &&
        disclosure == DisclosurePolicy.TEAM_TOTAL
    ) {
        null
    } else {
        val stock = initial.inventory
        ConditionsDto(
            RoleMapDto(stock.factory.value, stock.distributor.value, stock.wholesaler.value, stock.retailer.value),
            initial.flow.value,
            delays.order.weeks,
            delays.shipment.weeks,
            delays.production.weeks,
            disclosure.name,
        )
    }

internal fun GameEvent.AutoPlayerAssigned.toEncoded(): EventCodec.Encoded =
    enc(AutoPlayerAssignedDto.serializer(), AutoPlayerAssignedDto(role.name, policy.toDto()))

internal fun GameEvent.GameCreated.toEncoded(): EventCodec.Encoded =
    enc(
        GameCreatedDto.serializer(),
        GameCreatedDto(
            gameId.value.toString(),
            joinCode.value,
            settings.toDto(),
            retentionDays.value,
            facilitatorCredentialExpiresAt.toString(),
        ),
    )
