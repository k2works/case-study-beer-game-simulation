package beergame.persistence

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.right
import beergame.application.AppFailure
import beergame.application.DecisionNoteEntry
import beergame.application.PeripheralWrite
import beergame.application.Tx
import beergame.domain.GameId
import beergame.domain.Role

/**
 * 判断メモ（`decision_notes`。B21）の SQL。保存は同じゲーム・役割・週の行を消してから入れる（空のメモは消すだけ）。
 * 読むのは終了後の振り返りだけで、週の順、同じ週は役割の順（小売店から工場へ）に並べる。記入者は返さない。
 */
internal object JdbcDecisionNotes {
    fun save(
        tx: JdbcTx,
        write: PeripheralWrite.SaveDecisionNote,
    ) {
        tx.connection.prepareStatement(DELETE_SQL).use { ps ->
            ps
                .params()
                .uuid(write.gameId.value)
                .string(write.role.name)
                .int(write.week.value)
            ps.executeUpdate()
        }
        val note = write.note ?: return
        tx.connection.prepareStatement(INSERT_SQL).use { ps ->
            ps
                .params()
                .uuid(write.gameId.value)
                .string(write.role.name)
                .int(write.week.value)
                .uuid(write.participantId.value)
                .string(note.value)
                .instant(write.at)
            ps.executeUpdate()
        }
    }

    fun read(
        tx: Tx,
        gameId: GameId,
    ): Either<AppFailure, List<DecisionNoteEntry>> =
        tx.jdbc(OP_READ).flatMap { jdbcTx ->
            jdbcCall(OP_READ) {
                jdbcTx.connection.prepareStatement(SELECT_SQL).use { ps ->
                    ps.params().uuid(gameId.value)
                    ps.executeQuery().use { rs ->
                        buildList {
                            while (rs.next()) {
                                add(
                                    DecisionNoteEntry(
                                        Role.valueOf(rs.getString("role")),
                                        rs.getInt("week"),
                                        rs.getString("note"),
                                    ),
                                )
                            }
                        }.sortedWith(compareBy({ it.week }, { REVIEW_ORDER.indexOf(it.role) }))
                            .right()
                    }
                }
            }
        }

    /** 振り返りで立場を並べる順（小売店から工場へ）。ドメインの役割の順（工場から）の逆。 */
    private val REVIEW_ORDER: List<Role> = Role.entries.reversed()

    private const val OP_READ = "peripheral.decisionNotes"
    private const val DELETE_SQL = "DELETE FROM decision_notes WHERE game_id = ? AND role = ? AND week = ?"
    private const val INSERT_SQL =
        "INSERT INTO decision_notes (game_id, role, week, participant_id, note, written_at) VALUES (?, ?, ?, ?, ?, ?)"
    private const val SELECT_SQL = "SELECT role, week, note FROM decision_notes WHERE game_id = ?"
}
