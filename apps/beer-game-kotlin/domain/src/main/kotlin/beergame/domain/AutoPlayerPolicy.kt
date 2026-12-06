package beergame.domain

/**
 * 人が受け持たない役割の発注を、週初の状態から決める進め方（体験シミュレーション。BR-19）。
 * 同じ状態なら同じ発注になる純粋な規則で、乱数も時刻も使わない（AC7.1.5）。
 */
@Term("自動プレイヤー", "人が受け持たない役割の発注を、週初の状態から決まった規則で決める進め方", "BR-19")
sealed interface AutoPlayerPolicy {
    /** 週初の状態（在庫・受注残・その週の受注）から、その週の発注を決める。結果は 0〜1000 に収まる。 */
    fun orderFor(state: RoleState): Quantity

    /** 中継: その週の受注と同数を発注する。増幅を起こさない進め方。 */
    @Term("中継", "その週の受注と同数を発注する自動プレイヤーの進め方", "BR-19")
    data object PassThrough : AutoPlayerPolicy {
        override fun orderFor(state: RoleState): Quantity = clamp(state.orders.value)
    }

    /**
     * 在庫を戻す: 受注 + 調整率 ×（目標在庫 − 在庫 + 受注残）。待ち行列（発注済みで未着の量）は見ない。
     * 端数は四捨五入（0.5 は切り上げ）。人がよく取る、待ち行列を見落とした補充を模す。
     */
    @Term("在庫を戻す", "目標在庫との差の一定割合を、受注に上乗せして発注する自動プレイヤーの進め方", "BR-19")
    data class RestoreInventory(
        val target: Units,
        val adjustPercent: Int,
    ) : AutoPlayerPolicy {
        override fun orderFor(state: RoleState): Quantity {
            val gap = target.value - state.inventory.value + state.backlog.value
            val scaled = state.orders.value * PERCENT + adjustPercent * gap
            return clamp(Math.floorDiv(scaled + PERCENT / 2, PERCENT))
        }

        companion object {
            private const val DEFAULT_TARGET = 12
            private const val DEFAULT_ADJUST_PERCENT = 50

            /** 目標在庫 12（キットの初期在庫）、調整率 0.5。 */
            val DEFAULT: RestoreInventory = RestoreInventory(Units(DEFAULT_TARGET), DEFAULT_ADJUST_PERCENT)
        }
    }
}

private const val PERCENT = 100

private fun clamp(n: Int): Quantity = Quantity.ofClamped(n)
