package beergame.application

import arrow.core.Either
import arrow.core.nonEmptyListOf
import arrow.core.raise.either
import beergame.domain.Actor
import beergame.domain.DecisionNote
import beergame.domain.ExperienceScenario
import beergame.domain.GameId
import beergame.domain.Role
import beergame.domain.StoryCueId
import beergame.domain.StreamType
import beergame.domain.Week
import beergame.domain.dataOrNull
import beergame.domain.decisionNoteFor

/*
 * 物語の手がかりと判断メモ（US7.3・AC7.5.4。B21）の配線。規則（どの立場のどの週か、メモの長さ、付けられるゲーム）は domain が持つ。
 * 手がかりはシナリオの定数から要求時に導き、投影に持たない。判断メモは周辺ストア（`decision_notes`）に置き、終了後にだけ読む。
 */

/** 作成の冪等の本文に足す、手がかりの設定。既定（示す）は何も足さない（既存の本文を変えない）。 */
internal fun cuesBody(storyCues: Boolean): String = if (storyCues) "" else "|cues=off"

/** 保存の冪等の本文に足す、判断メモ。項目が無ければ何も足さない（既存の本文を変えない）。 */
internal fun noteBody(note: String?): String = note?.let { "|note=$it" }.orEmpty()

/**
 * メモを書けるゲームか。ゲームのストリームから設定を読み（追記と同じトランザクション）、体験シナリオでないゲームにメモを付けたら、
 * 項目の誤りにする。まだ無いゲームは、ここでは判定せず（書かず）、保存の判定に任せる。
 */
internal suspend fun Ports.noteAllowed(
    tx: Tx,
    gameId: GameId,
    note: DecisionNote?,
): Either<AppFailure, Boolean> =
    either {
        val read = events.read(tx, gameId, StreamType.GAME).bind()
        val settings =
            gameStream
                .replay(read)
                .bind()
                .dataOrNull()
                ?.settings
        if (settings == null) {
            false
        } else {
            decisionNoteFor(settings, note).mapLeft { AppFailure.Invalid(nonEmptyListOf(it)) }.bind()
            settings.scenario != null
        }
    }

/** 保存した参加者のメモの行。参加者でない操作者（代理入力など）は書かない。 */
internal fun noteWrites(
    ctx: Ctx,
    role: Role,
    week: Week,
    note: DecisionNote?,
): List<PeripheralWrite> =
    when (val actor = ctx.actor) {
        is Actor.Participant -> listOf(PeripheralWrite.SaveDecisionNote(ctx.gameId, role, week, actor.id, note, ctx.at))
        else -> emptyList()
    }

/** 参加者の、自分の立場の当週の手がかり。進行中の体験シナリオで、作成時に切っていないときだけ。 */
internal fun ProjectedGame.storyCueFor(role: Role?): StoryCueId? {
    val scenario = settings.scenario?.takeIf { settings.storyCues }
    val playing = status == GameStatus.STARTED && session?.status != SessionStatus.ENDED
    val week = session?.week?.takeIf { playing }?.let { Week.of(it).getOrNull() }
    return if (scenario != null && role != null && week != null) {
        ExperienceScenario.storyCue(scenario, role, week)?.id
    } else {
        null
    }
}

/** 振り返りに、体験の判断メモを付ける。体験でないゲームは、周辺ストアを読まない。 */
internal suspend fun Ports.withNotes(review: Review): Either<AppFailure, Review> {
    val experience = review.experience ?: return Either.Right(review)
    return events
        .transaction { tx -> peripheral.decisionNotes(tx, review.gameId) }
        .map { notes -> review.copy(experience = experience.copy(notes = notes)) }
}
