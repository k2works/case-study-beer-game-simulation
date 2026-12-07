package beergame.domain

// 設定の投影の値（`game_overview.settings_changes`、`game_settings.initial_conditions`）。

/** キットの値から変えた項目の名前（JSON の配列）。 */
internal fun settingsChangesJson(settings: GameSettings): Value =
    Value.Json(settings.changedFields().joinToString(prefix = "[", postfix = "]", separator = ",") { "\"${it.name}\"" })

internal fun initialConditionsJson(initial: InitialConditions): Value =
    Value.Json(
        Role.entries.joinToString(
            prefix = "{\"inventory\":{",
            postfix = "},\"flow\":${initial.flow.value}}",
            separator = ",",
        ) {
            "\"${it.name}\":${initial.inventory[it].value}"
        },
    )

/** 設定の種別の名前（`game_overview.settings_kind`）。 */
internal fun settingsKindName(kind: SettingsKind): String =
    when (kind) {
        is SettingsKind.Kit -> "KIT"
        is SettingsKind.Custom -> "CUSTOM"
        is SettingsKind.Scenario -> "SCENARIO"
    }

/** 自動の役割と方針の種別（`game_overview.auto_roles`。B17）。上流から下流の順の JSON オブジェクト。 */
internal fun autoRolesJson(autoRoles: Map<Role, AutoPlayerPolicy>): Value =
    Value.Json(
        Role.entries
            .mapNotNull { role -> autoRoles[role]?.let { "\"${role.name}\":\"${policyName(it)}\"" } }
            .joinToString(prefix = "{", postfix = "}", separator = ","),
    )

private fun policyName(policy: AutoPlayerPolicy): String =
    when (policy) {
        is AutoPlayerPolicy.PassThrough -> "PASS_THROUGH"
        is AutoPlayerPolicy.RestoreInventory -> "RESTORE_INVENTORY"
    }

/**
 * 体験のゲームの作成時の列。自動の役割（B18）: 体験では一次卸が常に中継（BR-18）なので、作成の時点で一次卸だけを書く
 * （準備中の部屋でも読めるようにするため。開始・切り替えで、全体を書き直す）。手がかり（B21）: 切ったときだけ false を書く
 * （NULL は示す）。体験でなければ、どちらも書かない。
 */
internal fun scenarioColumns(settings: GameSettings): Map<Column, Value> =
    if (settings.scenario == null) {
        emptyMap()
    } else {
        mapOf(Column("auto_roles") to autoRolesJson(mapOf(RELAY_ROLE to AutoPlayerPolicy.PassThrough))) +
            if (settings.storyCues) emptyMap() else mapOf(Column("story_cues") to Value.Bool(false))
    }
