package beergame.domain

import arrow.core.Either
import arrow.core.left
import arrow.core.right

/*
 * 物語の手がかりと判断メモ（US7.3。B21）。手がかりはシナリオの定数で、イベントに入れない（BR-21）。
 * 判断メモは体験者の自由な記述で、個人の記述を含みうるため、イベントに入れず周辺ストアに置く（D7）。
 */

/** 手がかりの識別子。文の正本は画面の定数（数量を含まない文。書籍の本文は引用しない）で、API は識別子だけを運ぶ。 */
enum class StoryCueId {
    RETAILER_WEEK_4,
    WHOLESALER_WEEK_6,
}

/** その立場の、その週の出来事。値は識別子・立場・週だけで、数量を持たない（AC7.3.2）。 */
@Term(
    "物語の手がかり",
    "体験シナリオの、その立場のその週にだけ示す出来事。数量を含まず、需要の値を明かさない。作成時に切れる",
    "BR-21、AC7.3.1〜7.3.3",
)
data class StoryCue(
    val id: StoryCueId,
    val role: Role,
    val week: Week,
)

/** 判断メモ。前後の空白を除いた 1〜140 文字（コードポイント）。空はメモ無し。 */
@Term(
    "判断メモ",
    "体験者が発注に付ける任意の文（140 文字以内）。終了後の振り返りでだけ見せ、保持期限後に消える。イベントに入れない",
    "AC7.3.4、AC7.3.5、AC7.5.4",
)
@JvmInline
value class DecisionNote private constructor(
    val value: String,
) {
    companion object {
        const val MAX_LENGTH = 140

        /** 空・空白だけ・null はメモ無し（null）。長すぎれば、前後の空白を除いた長さを添えて拒否する。 */
        fun of(raw: String?): Either<ValidationError.DecisionNoteTooLong, DecisionNote?> {
            val trimmed = raw?.trim().orEmpty()
            val length = trimmed.codePointCount(0, trimmed.length)
            return when {
                trimmed.isEmpty() -> null.right()
                length > MAX_LENGTH -> ValidationError.DecisionNoteTooLong(length).left()
                else -> DecisionNote(trimmed).right()
            }
        }
    }
}

/** 判断メモは体験シナリオのゲームにだけ付けられる。メモ無し（null）は、どのゲームでも受け付ける。 */
fun decisionNoteFor(
    settings: GameSettings,
    note: DecisionNote?,
): Either<ValidationError.DecisionNoteNotAllowed, DecisionNote?> =
    if (note == null || settings.scenario != null) note.right() else ValidationError.DecisionNoteNotAllowed.left()
