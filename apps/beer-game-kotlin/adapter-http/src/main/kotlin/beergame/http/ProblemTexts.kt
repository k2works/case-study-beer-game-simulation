package beergame.http

import beergame.domain.ValidationError

/** 入力の誤りを、項目と修正内容にする。文言は、画面の辞書が持つ文言と別（API の `message` は修正内容の要点）。 */
internal fun ValidationError.toFieldError(): FieldError =
    when (this) {
        is ValidationError.QuantityOutOfRange -> {
            FieldError("quantity", "数量は 0 以上 $max 以下の整数にしてください。")
        }

        is ValidationError.WeekOutOfRange -> {
            FieldError("week", "週は 1 以上 $max 以下の整数にしてください。")
        }

        is ValidationError.UnitsNegative -> {
            FieldError("units", "数量は 0 以上の整数にしてください。")
        }

        is ValidationError.MoneyNegative -> {
            FieldError("money", "金額は 0 以上にしてください。")
        }

        is ValidationError.VersionNegative -> {
            FieldError("version", "版は 0 以上の整数にしてください。")
        }

        is ValidationError.DisplayNameInvalid -> {
            FieldError("displayName", "表示名は 1 文字以上 80 文字以下にしてください。")
        }

        is ValidationError.JoinCodeInvalid -> {
            FieldError("joinCode", "参加コードの形式が正しくありません。")
        }

        is ValidationError.RetentionOutOfRange -> {
            FieldError("retentionDays", "保持日数は 1 以上 3650 以下の整数にしてください。")
        }

        is ValidationError.DemandSeriesInvalid -> {
            FieldError("demand", reason, weekIndex)
        }

        is ValidationError.ConditionOutOfRange -> {
            FieldError("conditions.$field", "${field.substringBefore('.')} は $min 以上 $max 以下の整数にしてください。")
        }

        is ValidationError.DecisionNoteTooLong -> {
            FieldError("note", "判断メモは 140 文字以内にしてください（いまは $length 文字）。")
        }

        is ValidationError.DecisionNoteNotAllowed -> {
            FieldError("note", "判断メモは、体験のゲームでだけ付けられます。")
        }

        is ValidationError.DisclosureUnknown -> {
            FieldError("conditions.disclosurePolicy", "公開範囲は TEAM_TOTAL か NONE にしてください。")
        }
    }

private val TITLES =
    mapOf(
        "game.invitation_invalid" to "参加コードが無効です。",
        "game.not_preparing" to "このゲームは、参加の受付を終了しています。",
        "game.already_created" to "このゲームは、すでに作成されています。",
        "game.participant_not_found" to "参加者が見つかりません。",
        "game.start_condition_not_met" to "4 つの役割に参加者がそろっていないため、開始できません。",
        "session.not_active" to "進行中ではありません。",
        "session.already_ended" to "すでに終了しています。",
        "session.already_started" to "すでに開始しています。",
        "session.week_advanced" to "週はすでに進んでいます。",
        "session.decision_conflict" to "入力が、別の操作で更新されました。",
        "session.decisions_changed" to "確定の根拠にした入力が、変わりました。",
        "session.incomplete_decisions" to "入力がそろっていないため、確定できません。",
        "session.paused" to "一時停止中です。",
        "session.not_paused" to "一時停止中ではありません。",
        "session.save_limit_reached" to "この週の保存回数の上限（9 回）に達しました。",
        "game.credential_already_revoked" to "この資格は、すでに失効しています。",
        "game.credential_not_revoked" to "この資格は失効していないため、再発行できません。",
        "game.not_ended" to "ゲームはまだ終了していないため、振り返りと出力は開けません。",
        "game.invitation_not_found" to "観察用の招待が見つかりません。",
        "game.role_not_playable_in_scenario" to "一次卸は、体験では自動の中継が受け持つため、選べません。",
        "game.no_human_role_in_experience" to "立場を選んだ参加者がいないため、開始できません。少なくとも 1 つの立場に参加してください。",
        "session.last_human_role" to "最後の人の立場は、自動に切り替えられません。",
        "session.role_is_auto" to "この役割は自動プレイヤーが受け持つため、入力できません。",
        "session.scenario_requires_auto_commit" to "体験のゲームは自動確定で進むため、手動確定には変えられません。",
    )

private val DETAILS =
    mapOf(
        "game.not_preparing" to "ゲームは準備中ではありません（開始済みです）。",
        "game.already_created" to "同じゲームを二重に作成することはできません。",
        "session.not_active" to "セッションは進行中ではありません。",
        "session.already_ended" to "セッションは終了しています。",
        "session.already_started" to "セッションは開始済みです。",
        "session.paused" to "セッションは一時停止中のため、入力の保存と週の確定はできません。",
        "session.not_paused" to "セッションは一時停止中ではありません。",
    )

internal fun titleOf(code: String): String = TITLES[code] ?: "リクエストを処理できません。"

internal fun detailOf(code: String): String? = DETAILS[code]
