package beergame.domain

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import java.time.Instant

/*
 * 体験シミュレーション（US7.1。B17）。書籍の物語の条件（シナリオ）で、立場を選んで一人で体験する。
 * 作成・参加・割り当て・自動の割り当て・開始を 1 つのコマンドの結果として、2 つのストリームへ同時に追記する。
 */

/** 体験シナリオの識別子。 */
@Term("体験シナリオ", "書籍の物語の条件（需要・初期値・最終週）を固定した設定。利用者は値を変えられない", "FR-19、BR-20")
enum class ScenarioId {
    LOVERS_BEER,
}

/** 体験シナリオの値（BR-20）。キットの初期値と遅延のまま、需要と最終週だけを物語に合わせる。 */
object ExperienceScenario {
    private const val FINAL_WEEK = 24
    private const val FIRST_DEMAND = 4
    private const val STEP_DEMAND = 8

    /** シナリオの設定。体験は自動確定で進める（BR-22）。 */
    fun settings(id: ScenarioId): GameSettings =
        when (id) {
            ScenarioId.LOVERS_BEER -> loversBeer
        }

    private val loversBeer: GameSettings =
        checkNotNull(
            GameSettings
                .kit(FINAL_WEEK, listOf(FIRST_DEMAND) + List(FINAL_WEEK - 1) { STEP_DEMAND }, CommitMode.AUTO)
                .getOrNull(),
        ) { "シナリオの定数が設定の検証を通らない" }.copy(scenario = ScenarioId.LOVERS_BEER)

    /** シナリオの物語の手がかり（AC7.3.1）。書籍の物語で、その立場が流行を知る週。 */
    fun storyCues(id: ScenarioId): List<StoryCue> =
        when (id) {
            ScenarioId.LOVERS_BEER -> loversBeerCues
        }

    /** [role] の [week] の手がかり。無ければ null。 */
    fun storyCue(
        id: ScenarioId,
        role: Role,
        week: Week,
    ): StoryCue? = storyCues(id).firstOrNull { it.role == role && it.week == week }

    private val loversBeerCues: List<StoryCue> =
        listOf(
            StoryCue(StoryCueId.RETAILER_WEEK_4, Role.RETAILER, cueWeek(Week.of(n = 4))),
            StoryCue(StoryCueId.WHOLESALER_WEEK_6, Role.WHOLESALER, cueWeek(Week.of(n = 6))),
        )

    private fun cueWeek(week: Either<ValidationError, Week>): Week = checkNotNull(week.getOrNull()) { "手がかりの週が範囲外" }

    /** シナリオの書籍の参考値（AC7.5.3）。立場ごとに週の昇順。 */
    fun bookReferences(id: ScenarioId): List<BookReference> =
        when (id) {
            ScenarioId.LOVERS_BEER -> loversBeerReferences
        }

    /**
     * 書籍の図 3-1〜3-8 から読み取った在庫の値（UI 設計の S15 に記録した値。2026-12-06）。単位は書籍のまま
     * （小売はケース、卸と工場はグロスやトラック台数）なので、シミュレーションの値と一致することは求めない（ASM-07）。
     */
    private val loversBeerReferences: List<BookReference> =
        listOf(
            BookReference(Role.RETAILER, week = 2, inventory = 8),
            BookReference(Role.RETAILER, week = 4, inventory = 1),
            BookReference(Role.RETAILER, week = 8, inventory = -8),
            BookReference(Role.RETAILER, week = 9, inventory = -11),
            BookReference(Role.RETAILER, week = 14, inventory = -1),
            BookReference(Role.RETAILER, week = 17, inventory = 45),
            BookReference(Role.RETAILER, week = 21, inventory = 98),
            BookReference(Role.RETAILER, week = 24, inventory = 94),
            BookReference(Role.WHOLESALER, week = 9, inventory = -43),
            BookReference(Role.WHOLESALER, week = 14, inventory = -49),
            BookReference(Role.WHOLESALER, week = 17, inventory = 109),
            BookReference(Role.WHOLESALER, week = 21, inventory = 220),
            BookReference(Role.WHOLESALER, week = 24, inventory = 220),
            BookReference(Role.FACTORY, week = 21, inventory = 125),
            BookReference(Role.FACTORY, week = 24, inventory = 135),
        )
}

/** 書籍の参考値の 1 点。[inventory] は在庫（マイナスは受注残）で、単位は書籍のまま。 */
@Term(
    "書籍の参考値",
    "書籍の物語の図から読み取った、立場ごとの在庫（マイナスは受注残）。振り返りで自分たちの結果と並べるだけで、計算に使わない",
    "FR-23、ASM-07",
)
data class BookReference(
    val role: Role,
    val week: Int,
    val inventory: Int,
)

/**
 * 一人で体験を始める（AC7.1.1〜7.1.3）。[perspective] の役割を [participantId] が受け持ち、ほかの役割は自動プレイヤー。
 * 一次卸は立場に選べず、常に中継（BR-18）。ほかの自動の役割は [autoPolicy]。
 */
data class CreateExperience(
    override val actor: Actor,
    override val at: Instant,
    val gameId: GameId,
    val joinCode: JoinCode,
    val participantId: ParticipantId,
    val perspective: Role,
    val autoPolicy: AutoPlayerPolicy,
    val retentionDays: RetentionDays,
    val facilitatorCredentialExpiresAt: Instant,
    val participantCredentialExpiresAt: Instant,
    val scenario: ScenarioId = ScenarioId.LOVERS_BEER,
    /** 物語の手がかりを示すか（AC7.3.3。B21）。 */
    val storyCues: Boolean = true,
) : Command

/** 判定順: 作成済み → 操作者（匿名だけ）→ 立場。ゲームのイベントを畳み込んだ状態から、開始と同じ形でセッションの開始を作る。 */
fun createExperience(
    game: GameState,
    session: SessionState,
    command: CreateExperience,
): Either<DomainError, StartDecision> =
    either {
        ensure(game is GameState.NotCreated && session is SessionState.NotStarted) { GameError.AlreadyCreated }
        ensure(command.actor is Actor.Anonymous) { GameError.Forbidden("作成は匿名の操作者だけができる") }
        ensure(command.perspective != RELAY_ROLE) { GameError.RoleNotPlayableInScenario(command.perspective) }
        val gameEvents = experienceGameEvents(command)
        val data = checkNotNull(gameEvents.fold(game, ::evolveGame).dataOrNull()) { "作成のイベントでゲームができない" }
        StartDecision(game = gameEvents, session = listOf(sessionStartedOf(data)))
    }

private fun experienceGameEvents(command: CreateExperience): List<GameEvent> {
    val autoRoles =
        Role.entries
            .filter { it != command.perspective }
            .map { role ->
                GameEvent.AutoPlayerAssigned(
                    role,
                    if (role == RELAY_ROLE) AutoPlayerPolicy.PassThrough else command.autoPolicy,
                )
            }
    return listOf(
        GameEvent.GameCreated(
            command.gameId,
            command.joinCode,
            ExperienceScenario.settings(command.scenario).copy(storyCues = command.storyCues),
            command.retentionDays,
            command.facilitatorCredentialExpiresAt,
        ),
        GameEvent.ParticipantJoined(command.participantId, command.participantCredentialExpiresAt),
        GameEvent.RoleAssigned(command.participantId, command.perspective),
    ) + autoRoles + GameEvent.GameStarted(command.gameId)
}
