package beergame.domain

/** 入力の形の誤り。境界で値オブジェクトを作るときに、可能な限りすべて集めて返す。 */
sealed interface ValidationError {
    data class QuantityOutOfRange(
        val actual: Int,
        val max: Int,
    ) : ValidationError

    data class WeekOutOfRange(
        val actual: Int,
        val max: Int,
    ) : ValidationError

    data class UnitsNegative(
        val actual: Int,
    ) : ValidationError

    data class MoneyNegative(
        val actual: Long,
    ) : ValidationError

    data class VersionNegative(
        val actual: Long,
    ) : ValidationError

    /** 前後の空白を除いた長さ（文字数）が 1〜80 でない。 */
    data class DisplayNameInvalid(
        val length: Int,
    ) : ValidationError

    /** 判断メモが、前後の空白を除いて 140 文字を超える（B21）。 */
    data class DecisionNoteTooLong(
        val length: Int,
    ) : ValidationError

    /** 体験シナリオでないゲームの発注に、判断メモを付けようとした（B21）。 */
    data object DecisionNoteNotAllowed : ValidationError

    /** 参加コードが 8 桁に満たない（推測困難な乱数から作る）。 */
    data class JoinCodeInvalid(
        val length: Int,
    ) : ValidationError

    /** 保持日数が 1〜3650 でない。 */
    data class RetentionOutOfRange(
        val actual: Int,
    ) : ValidationError

    /** カスタム条件の範囲外（B7）。[field] は `initialInventory.RETAILER` のような項目名。 */
    data class ConditionOutOfRange(
        val field: String,
        val min: Long,
        val max: Long,
        val actual: Long,
    ) : ValidationError

    /** 公開範囲が TEAM_TOTAL でも NONE でもない（B7）。 */
    data class DisclosureUnknown(
        val actual: String,
    ) : ValidationError

    /** 需要系列の誤り。[weekIndex] は対象の週（1 始まり）で、利用者に修正すべき週を示す（AC1.1.2）。 */
    data class DemandSeriesInvalid(
        val weekIndex: Int,
        val reason: String,
    ) : ValidationError
}
