---
type: Design
title: "ドメインモデル設計 - ビールゲームシミュレーション（Kotlin 版）"
description: "Kotlin 版のドメインモデル。イベントソーシングに合わせ、Game・Session の 2 ストリームごとに State・Command・Event・DomainError を sealed interface で定義し、decide / evolve、simulateWeek、値オブジェクト、投影、全イベント一覧を整理した正本。"
tags: [design]
status: draft
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-15T22:04:25Z }
---

# ドメインモデル設計 - ビールゲームシミュレーション（Kotlin 版）

## 概要

本書は、beer-game-kotlin のドメインモデルを定義します。機能と振る舞いは [beer-game2 のドメインモデル](../beer-game-ts/domain-model.md) を正本として引き継ぎ、次の 3 点を **Kotlin・関数型・イベントソーシング（ES）+ CQRS** で設計し直します。

- 状態はイベントの列です。集約は `decide(state, command): Either<DomainError, List<Event>>` と `evolve(state, event): State` の 2 つの純粋関数で表します（[ガイド §7.3](../../reference/関数型プログラミングガイド_Kotlin編.md)、[§7.4](../../reference/関数型プログラミングガイド_Kotlin編.md)）。
- ADT（State・Command・Event・DomainError）は `sealed interface` と `data class` / `value class` で表し、失敗は例外でなく `Either` と `Raise` で返します（[ガイド §3.5](../../reference/関数型プログラミングガイド_Kotlin編.md)）。
- 読み取りは、イベントを畳み込む純粋関数（投影）に分けます（CQRS、[ガイド §7.5](../../reference/関数型プログラミングガイド_Kotlin編.md)）。

入力は [要件定義](../../requirements/beer-game-ts/requirements_definition.md)（BR-01〜BR-17、FR-01〜FR-18、NFR-01〜NFR-12）、[システムユースケース](../../requirements/beer-game-ts/system_usecase.md)、[ユーザーストーリー](../../requirements/beer-game-ts/user_story.md) です。**`docs/` を設計の正本**とします。実装コードはまだ存在しません。本書の Kotlin のコードは、型と関数の形を示す設計上のスケッチです。

### 設計の前提と原則

- 学習用シミュレーションであり、勝敗の判定でなく「構造が振る舞いを生む」ことの体験が目的です。
- 参加者はアカウントを作らず、参加コードと表示名で参加します。観察者は観察用の招待で参加します。
- 週次の計算は決定論的で、同じ入力から同じ結果を返します（NFR-01）。
- プレイ中は役割ごとに見える情報を制限し、終了後に全役割の時系列を開示します。
- **ルールは集約（`decide`）が持ちます。** アプリケーション層は、イベントの読み込み、`decide` の呼び出し、追記だけを行い、業務ルールを持ちません。
- **ドメインは純粋です。** 時刻、乱数、資格のダイジェスト、永続化は境界（アダプター）が担い、コマンドの値として渡します（[ガイド §4.4](../../reference/関数型プログラミングガイド_Kotlin編.md)）。
- 集約は、整合性が必要な最小の範囲です。他の集約へは識別子で参照します。
- **個人情報と秘密は、イベントに入れません**（NF-S14）。イベントには識別子と有効期限だけを置きます（[データモデル](./data-model.md) の周辺ストア）。

## 戦略的設計

### 境界付けられたコンテキストの分類

| コンテキスト | 分類 | 理由 | 集約・主な要素 |
| :--- | :--- | :--- | :--- |
| シミュレーション計算 | 中核 | JSD 改訂版キットの 12 ステップと遅延を忠実に再現することが教材価値そのもの | 純粋関数 `simulateWeek` |
| 進行（プレイ） | 中核 | 4 役割の意思決定を揃えて週を一度だけ確定する整合性。共同入力と自動確定がここにある | Session 集約（`session` ストリーム） |
| 準備（設定と参加） | 補完 | カスタム条件、参加者・共同担当・観察者の管理。規則は多いが、更新頻度は低い | Game 集約（`game` ストリーム） |
| 学習ビュー | 補完 | 開示範囲（逆算で個別値が漏れない集計）に固有のルールがある | 投影（読み取りモデル） |
| 保持と削除 | 一般 | 期限後の一括削除と再試行は一般的な仕組み | RetentionSaga（プロセスマネージャー） |

### コンテキストマップ

```plantuml
@startuml
title コンテキストマップ（Kotlin 版）

package "準備" {
  component "Game 集約\n（game ストリーム）\ndecideGame / evolveGame" as GAME
}
package "進行" {
  component "Session 集約\n（session ストリーム）\ndecideSession / evolveSession" as SESS
}
package "計算" {
  component "simulateWeek\n（純粋関数）" as SIM
}
package "学習ビュー（CQRS の読み取り側）" {
  component "投影\nproject: Event -> List<RowChange>" as LV
}
package "保持と削除" {
  component "RetentionSaga\n（プロセスマネージャー）" as RT
}

GAME --> SESS : startGame が両ストリームへ\n同一トランザクションで追記する
SESS --> SIM : 週確定で呼ぶ（decide の中）
LV ..> GAME : イベントを畳み込む
LV ..> SESS : イベントを畳み込む
RT ..> GAME : 期限到達の検出（保持方針の投影）\nと game_roots の削除
@enduml
```

- 実線は、同期の呼び出しです。点線は、イベントの購読または参照です。
- `Session` は、開始時のイベント（`SessionStarted`）に、設定と役割の割り当ての**写し**を持ちます。以後は `Game` のストリームを読まずに、操作者の役割の確認と週の確定ができます（設計判断 D4）。
- 2 つのストリームにまたがるコマンドは `StartGame` だけです（設計判断 D3）。

## ユビキタス言語

beer-game2 の用語を引き継ぎます（定義は [beer-game2](../beer-game-ts/domain-model.md) を参照）。ES で加わった用語と、コード上の名称を示します。**B5 以降に書くコードの用語は、型の注釈 `@Term` から生成した [用語集](./generated/glossary.md) が正本**です（手で複製しません。変更の表 40）。

| 用語 | コード上の名称 | 定義 |
| :--- | :--- | :--- |
| ストリーム | `StreamType`（`GAME`、`SESSION`） | 1 つの集約のイベントの列。1 ゲームにつき `game` と `session` の 2 本。識別は `(GameId, StreamType)` |
| ストリームの版 | `StreamVersion` | ストリームに追記したイベントの通し番号（1 から）。楽観的並行制御に使う。`State.version` と等しい |
| コマンド | `GameCommand`、`SessionCommand` | 利用者の意図。現在の状態に照らして検証され、成功すればイベントになる |
| イベント | `GameEvent`、`SessionEvent` | 起きた事実。過去形で命名し、変更しない。状態の唯一の源 |
| 決定 | `decide` | `(State, Command) -> Either<DomainError, List<Event>>`。純粋 |
| 進化 | `evolve` | `(State, Event) -> State`。純粋で全域（失敗しない） |
| 再生 | `replay` | イベント列を `fold(evolve)` で状態へ畳み込むこと。検証上の性質は「永続化往復の同値性」「計算と事実の一致」「投影の整合」の 3 つに分ける（週次計算の節） |
| 投影 | `project` | 1 件のイベントから、読み取りモデルの行の変更の列（`List<RowChange>`）を作る純粋関数。他の投影を読まない |
| 意思決定の版 | `DecisionVersion` | 役割ごと・週ごとの意思決定の版。共同入力の競合検出に使う。**ストリームの版とは別** |
| 操作者 | `Actor` | コマンドを発行した主体（進行役・参加者・観察者・匿名） |
| 周辺ストア | — | イベントに入れない個人情報（表示名）と秘密（資格ダイジェスト）の保存先（[データモデル](./data-model.md)） |

## 戦術的設計

### 全体像

```plantuml
@startuml
title 集約と主な要素（Kotlin 版）

package "Game 集約（準備）" {
  class GameState <<sealed interface>> {
    NotCreated
    Preparing
    Started
  }
  class GameCommand <<sealed interface>>
  class GameEvent <<sealed interface>>
  class GameError <<sealed interface>>
  class "decideGame(state, command)" as DG <<純粋関数>>
  class "evolveGame(state, event)" as EG <<純粋関数>>
}

package "Session 集約（進行）" {
  class SessionState <<sealed interface>> {
    NotStarted
    Active
    Paused
    Ended
  }
  class SessionCommand <<sealed interface>>
  class SessionEvent <<sealed interface>>
  class SessionError <<sealed interface>>
  class "decideSession(state, command)" as DS <<純粋関数>>
  class "evolveSession(state, event)" as ES <<純粋関数>>
}

class "startGame(game, session, command)" as SG <<純粋関数・2 ストリーム>>
class "simulateWeek(...)" as SW <<純粋関数>>

DG ..> GameEvent
EG ..> GameState
DS ..> SessionEvent
ES ..> SessionState
DS ..> SW : 週確定
SG ..> DG : 開始条件の検査
SG ..> DS : Session の初期イベント
@enduml
```

### 値オブジェクト

不変で、属性値が同じなら同じものとして扱います。**スマートコンストラクタ**（`of`）で生成時に検証し、不正な値が存在できないようにします。`value class` はコンパイル時に型を区別するゼロコストの包みです（`GameId` と `ParticipantId` を取り違えられません）。検証は `Either` で返し、複数の入力はエラーを集めます（[ガイド §3.4](../../reference/関数型プログラミングガイド_Kotlin編.md)）。

```kotlin
@JvmInline value class GameId(val value: UUID)
@JvmInline value class ParticipantId(val value: UUID)

@JvmInline value class Quantity private constructor(val value: Int) {
    companion object {
        const val DEFAULT_MAX = 1000
        fun of(n: Int): Either<ValidationError.QuantityOutOfRange, Quantity> =
            if (n in 0..DEFAULT_MAX) Quantity(n).right()
            else ValidationError.QuantityOutOfRange(n, DEFAULT_MAX).left()
    }
}

enum class Role { FACTORY, DISTRIBUTOR, WHOLESALER, RETAILER }   // 上流から下流の順

/** 4 役割すべてに値を持つ総称コンテナ。部分的な Map を作れないため、「4 役割が揃う」を型で表す */
data class RoleMap<out A>(val factory: A, val distributor: A, val wholesaler: A, val retailer: A) {
    operator fun get(role: Role): A = when (role) {
        Role.FACTORY -> factory; Role.DISTRIBUTOR -> distributor
        Role.WHOLESALER -> wholesaler; Role.RETAILER -> retailer
    }
    fun <B> map(f: (Role, A) -> B): RoleMap<B> = /* 4 役割に f を適用 */ TODO()
}
```

| 値オブジェクト | 型（コード上の名称） | 属性・制約 |
| :--- | :--- | :--- |
| 識別子 | `GameId`、`ParticipantId`、`ObserverId`、`InvitationId` | UUID を包む `value class`。**セッションの識別子は `GameId` と同じ**（1 ゲーム 1 セッション。`SessionId` は導入しない） |
| 役割（Role） | `enum class Role` | FACTORY、DISTRIBUTOR、WHOLESALER、RETAILER。上流から下流の順序を持つ |
| 役割ごとの値 | `RoleMap<A>` | 4 役割すべての値。意思決定が揃った状態、役割状態、週結果に使う |
| 数量（Quantity） | `value class Quantity` | 0 以上の整数、上限あり（既定 1000）。**発注数・生産要請数だけ**（入力の値） |
| 流れの数量（Units） | `value class Units` | 上限のない非負の整数。在庫・受注残・出荷・待ち行列の中身・入荷・受注など、**流れの数量**。1000 を超えうるため `Quantity` と分ける。`Quantity.toUnits()` で変換する（B1 の実装で追加。変更 #25） |
| 週（Week） | `value class Week` | 1 から最終週まで（1〜50） |
| 金額（Money） | `value class Money` | 最小単位（整数）。在庫単価・受注残単価・週次費用。小数を持たない |
| 需要系列（DemandSeries） | `value class DemandSeries` | 各週の顧客需要。長さは最終週以上。**B1 の実装は、各週を 0〜1000 の整数で検証する**（需要の上限は未決。未決事項） |
| 遅延（Delay） | （B1 では値オブジェクトを作らない） | 週数。注文、配送、生産ごと。キットの既定は 2。**B1 は遅延を待ち行列の長さで表し、`Delay` 型は作らない**（カスタムの遅延は B7。遅延 0 を許すかは未決。未決事項） |
| 待ち行列（Pipeline） | `value class Pipeline` | `List<Units>`。**長さは「遅延 − 1」**（キットの 2 週遅延なら 1 段。遅延 1 週なら空）。当週に到着する分は待ち行列でなく `RoleState.arrivals` に別に持つ（実効の遅延が 1 週長くならないように。B1 の実装で確定。変更 #26） |
| 初期条件（InitialConditions） | `data class` | 各役割の初期在庫、初期の注文・配送・生産の待ち行列。既定はキット準拠（在庫 12、各段 4） |
| 費用方針（CostPolicy） | `data class` | 在庫単価、受注残単価。既定は 0.50 と 1.00（最小単位で保持） |
| 公開範囲（DisclosurePolicy） | `enum class` | プレイ中に観察者へ見せる範囲。既定はチーム合計（寄与者が 2 未満なら非表示） |
| 確定方式（CommitMode） | `enum class` | `MANUAL`（既定）、`AUTO` |
| 設定の種別（SettingsKind） | `sealed interface` | `Kit` または `Custom(changes: Set<SettingsField>)`。設定から**導出**して保持する |
| ゲーム設定（GameSettings） | `data class` | 上記の組。`of` で全項目を検証し、エラーを集める。**B1 の実装は、キット準拠の項目だけ**（`finalWeek`、`demand`、`costPolicy`、`commitMode`）を持ち、生成は `GameSettings.kit(...)`。初期条件・遅延・公開範囲・`SettingsKind`・`KitPreset.classify` は B7（変更 #27）。`simulateWeek` が使う最小の設定（最終週、需要系列、費用方針）は `SimulationSettings` で、`GameSettings.simulation()` が作る |
| 役割状態（RoleState） | `data class` | 在庫、受注残、**2 つの `Pipeline`（`orderPipeline`＝上流へ送った注文のうち未着の分。工場は常に空。`deliveryPipeline`＝上流から（工場は自分の生産から）未着の品物）**、累積費用、**当週に処理する入荷（`arrivals`）**、**当週の受注（`orders`。小売店は当週の顧客需要）**。`arrivals` と `orders` は、前の週の確定（`simulateWeek`）が次週分まで計算して `nextStates` に入れる（M2。最初の週は `initialStates` が持つ） |
| 役割別の週結果（RoleWeekResult） | `data class` | 受注（需要）、出荷、**発注（その週の意思決定）**、週末在庫、週末受注残、週次費用、累積費用 |
| 表示名（DisplayName） | `value class` | 前後の空白を除いて 1〜80 文字。**イベントには入れない** |
| 参加コード・招待コード | `JoinCode`、`InvitationCode` | 推測困難な乱数から作る（8 桁以上）。**2 つは別の型・別の値**。招待コードの値はイベントに入れない |
| 資格の有効性（CredentialValidity） | `data class` | **有効期限と、失効したか（`revoked`）**。`status(now)` が有効（VALID）・失効（REVOKED）・期限切れ（EXPIRED）を返す純粋関数。失効は期限より優先し、期限の瞬間から使えない。**発行・失効の時刻は、`evolve` が時刻を読まないので状態に持たない**（イベントの封筒の `occurredAt` と、周辺ストアの `credentials.revoked_at` が持つ。B5 Step 3） |
| 資格の主体（CredentialSubject） | `sealed interface` | `Facilitator(gameId)`、`Participant(id)`、`Observer(id)`（B9）。観察者は参加（`ObserverJoined`）で資格を持つが、失効・再発行・復帰の対象ではない（観察者の復帰は未決のまま。復帰資格は発行しない）。失効・再発行の対象は参加者だけ（ゲート 1 の決定）。 |
| 保持方針（RetentionPolicy） | `data class` | 保持日数 1〜3650（既定 90）、保持開始、削除期限。**beer-game2 にあった「方針の版」は持たない**（方針は 1 ゲームにつき 1 つで、作成後に変わらない。版を比べる相手がいないため。保持日数を変える機能を足すときに版を導入する） |
| 操作者（Actor） | `sealed interface` | `Facilitator(gameId)`、`Participant(id)`、`Observer(id)`、`Anonymous`。認証はアダプターが行い、結果の `Actor` をコマンドに載せる |
| ストリームの版（StreamVersion） | `value class` | 単調に増える整数。楽観的並行制御の期待値 |
| 意思決定の版（DecisionVersion） | `value class` | 役割・週ごとに 0 から。保存のたびに 1 増える |

**検証の誤りと業務ルールの失敗を分けます。** 入力の形（範囲外・空・不正な型）は `ValidationError` として、境界でコマンドを作るときに**すべて集めて**返します。状態に照らした業務ルール違反は `DomainError` として、`decide` が 1 件返します。

```kotlin
sealed interface ValidationError {
    data class QuantityOutOfRange(val actual: Int, val max: Int) : ValidationError
    data class FinalWeekOutOfRange(val actual: Int) : ValidationError
    data class DemandSeriesInvalid(val weekIndex: Int, val reason: String) : ValidationError  // 対象週を示す（AC1.1.2）
    data class DisplayNameInvalid(val length: Int) : ValidationError
    data class RetentionOutOfRange(val actual: Int) : ValidationError
    // 初期在庫、遅延、単価などの範囲外も同様に項目ごとに持つ
}

fun GameSettings.Companion.of(raw: RawSettings): Either<NonEmptyList<ValidationError>, GameSettings> = either {
    zipOrAccumulate(
        { checkFinalWeek(raw.finalWeek) },
        { checkDemand(raw.demand, raw.finalWeek) },
        { checkInitialConditions(raw.initialConditions) },
        { checkCostPolicy(raw.costPolicy) },
        { checkDelays(raw.delays) },
    ) { fw, demand, init, cost, delays -> GameSettings(fw, demand, init, cost, delays, raw.disclosure, raw.commitMode) }
}
```

`SettingsKind` は、`KitPreset.classify(settings)` が導出する純粋関数です。キット準拠値から変えた項目（`SettingsField`: 週数、需要系列、初期条件、費用単価、遅延）を列挙し、1 つでも変えたら `Custom` とします（BR-14）。

### 共通の型

```kotlin
/** 全イベントに付く封筒。ペイロードとは別に、永続化と追跡に必要な項目を持つ */
data class EventEnvelope<out E>(
    val eventId: UUID, val gameId: GameId, val streamType: StreamType,
    val streamVersion: StreamVersion,       // 1 から。ストリームの中で連続する
    val schemaVersion: Int,                 // ペイロードの版（データモデルの上げ下ろし規則）
    val actor: ActorRef,                    // 種別と ID だけ（表示名を含めない）
    val correlationId: UUID,                // HTTP からログ・イベント・通知まで伝える
    val commandId: UUID,                    // 同じコマンドから生まれたイベントを束ねる
    val occurredAt: Instant,                // コマンドが運んだ時刻（decide は時計を持たない）
    val payload: E,
)

/** 全コマンドが持つ共通項目 */
sealed interface Command { val actor: Actor; val at: Instant }
```

エラーを HTTP の状態へ写す責務は、アダプター（[バックエンドアーキテクチャ](./architecture-backend.md)）が持ちます。ドメインのエラーは、次の分類を持ちます。

| 分類 | 意味 | 例 |
| :--- | :--- | :--- |
| `Forbidden` | 操作者に権限がない | 進行役以外の割り当て、他役割への入力、観察者の操作 |
| `NotFound` | 対象が存在しない | 未知の参加者、未知の招待 |
| `InvalidState` | 現在の状態では許されない | 準備中でない参加、一時停止中の確定 |
| `Conflict` | 競合または古い要求 | 意思決定の版違い、週が進んだ後の要求（`WeekAdvanced`）、確定の前に入力が変わった（`DecisionsChanged`） |
| `RuleViolation` | 業務ルール違反 | 開始条件の不足、入力が揃わない週確定 |

**すべての `DomainError`（`GameError`・`SessionError`）は、安定した `code` と `category` を持ちます。** `code` は、小文字のドット区切り `<領域>.<名前>` の 1 つの書式です。problem+json の `type`（`/problems/{code}`）と拡張メンバー `code` に同じ値を入れ、フロントエンドの表示文言の辞書の鍵にも使うため、一度決めたら変えません（例: `session.week_advanced`、`session.decision_conflict`、`session.decisions_changed`、`game.invitation_invalid`）。`category` は上の分類で、HTTP の状態への写像の入力になります。

```kotlin
sealed interface DomainError { val code: String; val category: ErrorCategory }
enum class ErrorCategory { Forbidden, NotFound, InvalidState, Conflict, RuleViolation }
// 例: data class WeekAdvanced(val requested: Week, val current: Week) : SessionError {
//         override val code = "session.week_advanced"; override val category = ErrorCategory.Conflict }
//      data class DecisionsChanged(val week: Week, val current: Map<Role, DecisionEntry>) : SessionError {
//         override val code = "session.decisions_changed"; override val category = ErrorCategory.Conflict }
```

`WeekAdvanced` は「確定で週が進んだ後の要求」を表します。`SaveDecision`、`SubmitProxyDecision`、`CommitWeek` が `requestedWeek` を持ち、現在の週と違えば返します。`DecisionConflict`（同じ週で他の人が先に保存した）、`DecisionsChanged`（確定の根拠にした入力が、確定の前に変わった）とは別の分類で、画面の文言も別です（[UI 設計](./ui-design.md)）。`StaleVersion`（`session` ストリームの版による確定の検査）は廃止しました（設計判断 D10）。

**`DomainError` の `code` の一覧（B1 の実装で確定した分。2026-11-14）。** `DomainFoundationSpec` が一覧を固定しています。HTTP の層（アプリケーション・アダプター）が返す `code` と、`ValidationError` の `validation.invalid_input` は `DomainError` ではなく、[バックエンドアーキテクチャ](./architecture-backend.md) の表が持ちます。

| `code` | 型 | 分類 | 状態 |
| :--- | :--- | :--- | :--- |
| `game.already_created` | `GameError.AlreadyCreated` | `InvalidState` | 409 |
| `game.not_preparing` | `GameError.NotPreparing` | `InvalidState` | 409。**受付終了（開始済み）後の参加はこの `code`**（下記） |
| `game.forbidden` | `GameError.Forbidden` | `Forbidden` | 403（HTTP では `app.unauthorized` の同じ本文に写す） |
| `game.participant_not_found` | `GameError.ParticipantNotFound` | `NotFound` | 404 |
| `game.start_condition_not_met` | `GameError.StartConditionNotMet` | `RuleViolation` | 422（`missingRoles` を添える） |
| `game.invitation_invalid` | `GameError.InvitationInvalid` | `Forbidden` | 403。**参加コードの不明・形式不正を区別しない**。参加では、境界が参加コードからゲームを引けなかったときに使う（`decide` は返さない）。**B9: 観察用の招待では、`decideJoinAsObserver` が、不明・失効・期限切れを区別せず返す**。`DomainError` が封印されているため `domain` に置く |
| `game.invitation_not_found` | `GameError.InvitationNotFound` | `NotFound` | 404（B9。失効させようとした観察用の招待が、このゲームに無い）。失効済みの招待の再失効は `game.credential_already_revoked`（409）を使う |
| `game.credential_already_revoked` | `GameError.CredentialAlreadyRevoked` | `InvalidState` | 409（B5。すでに失効した資格をもう一度失効させる。ゲート 1 の決定） |
| `game.credential_not_revoked` | `GameError.CredentialNotRevoked` | `InvalidState` | 409（B5。失効していない資格の再発行を拒否する。ゲート 1 の決定。期限切れで未失効の資格も、先に失効させてから再発行する） |
| `session.not_active` | `SessionError.NotActive` | `InvalidState` | 409（**未開始**だけ。B5 で、停止中は下の `session.paused` に分けた） |
| `session.paused` | `SessionError.Paused` | `InvalidState` | 409（B5。一時停止中の保存・確定、二重の停止。ゲート 1 の決定で新設） |
| `session.not_paused` | `SessionError.NotPaused` | `InvalidState` | 409（B5。一時停止中でない再開。冪等な 200 にしない決定） |
| `session.save_limit_reached` | `SessionError.SaveLimitReached` | `InvalidState` | 409（B5。1 役割・1 週あたり 9 回〔代理入力を含む〕を超える保存。NF-C8） |
| `session.already_ended` | `SessionError.AlreadyEnded` | `InvalidState` | 409 |
| `session.already_started` | `SessionError.AlreadyStarted` | `InvalidState` | 409（開始済みのゲームの再開始） |
| `session.forbidden` | `SessionError.Forbidden` | `Forbidden` | 403（HTTP では `app.unauthorized` と同じ本文） |
| `session.week_advanced` | `SessionError.WeekAdvanced` | `Conflict` | 409 |
| `session.decision_conflict` | `SessionError.DecisionConflict` | `Conflict` | 409 |
| `session.decisions_changed` | `SessionError.DecisionsChanged` | `Conflict` | 409 |
| `session.incomplete_decisions` | `SessionError.IncompleteDecisions` | `RuleViolation` | 422（`missingRoles` を添える） |

`NotStarted` の `SessionError` は作りません（B1 は未開始を `NotActive` で表す）。**受付終了後の参加は、設計の表（無効・終了済み・不明・失効を区別しない 403）でなく、409 `game.not_preparing` とします**。AC1.2.2 のシナリオが「受付が終了している」という理由を示すことを求めるためです（実装が正しいと判断して設計を直した。B1 計画 Step 8 の食い違い 5）。参加コードの不明・形式不正は、403 `game.invitation_invalid` の同じ本文です。

### Game 集約（準備）

ストリームは `game`。1 ゲームにつき 1 本です。集約は、設定、参加者、役割の割り当て、観察用の招待、資格の有効性を所有します。トランザクション境界は 1 回のコマンドです。

#### State

```kotlin
sealed interface GameState {
    val version: StreamVersion

    data object NotCreated : GameState                       // ストリームが空
    data class Preparing(val data: GameData) : GameState     // 参加・割り当てを受け付ける（実装の `GameData` は設定・参加者・割り当てと、B5 で足した資格 `credentials`、B9 で足した招待 `invitations`・観察者 `observers`。保持方針 `retention` は未実装）
    data class Started(val data: GameData) : GameState       // 設定を固定。割り当ては、入れ替え（下の「役割の入れ替え」）だけが変える
}

data class GameData(
    val gameId: GameId,
    val settings: GameSettings,
    val retention: RetentionPolicy,
    val participants: Map<ParticipantId, ParticipantEntry>,    // role は null でもよい
    val invitations: Map<InvitationId, InvitationEntry>,
    val observers: Map<ObserverId, InvitationId>,
    val credentials: Map<CredentialSubject, CredentialValidity>,
)
data class ParticipantEntry(val role: Role?)
```

`Ended` は持ちません。ゲームの終了は進行（Session）の事実であり、`game` ストリームには書きません。ゲームの状態（準備中・開始済み・終了）は、投影 `game_overview` が両ストリームから導出します（設計判断 D2）。

#### Command

```kotlin
sealed interface GameCommand : Command {
    data class CreateGame(override val actor: Actor, override val at: Instant, val gameId: GameId,
        val joinCode: JoinCode, val settings: GameSettings, val retentionDays: Int,
        val facilitatorCredentialExpiresAt: Instant) : GameCommand
    data class JoinGame(override val actor: Actor, override val at: Instant, val participantId: ParticipantId,
        val displayName: DisplayName, val credentialExpiresAt: Instant) : GameCommand
    data class AssignRole(override val actor: Actor, override val at: Instant, val participantId: ParticipantId, val role: Role) : GameCommand
    data class UnassignRole(override val actor: Actor, override val at: Instant, val participantId: ParticipantId) : GameCommand
    data class InviteObserver(override val actor: Actor, override val at: Instant, val invitationId: InvitationId, val expiresAt: Instant) : GameCommand
    data class RevokeObserverInvitation(override val actor: Actor, override val at: Instant, val invitationId: InvitationId) : GameCommand
    data class JoinAsObserver(override val actor: Actor, override val at: Instant, val observerId: ObserverId,
        val invitationId: InvitationId, val displayName: DisplayName, val credentialExpiresAt: Instant) : GameCommand
    data class RevokeCredential(override val actor: Actor, override val at: Instant, val subject: CredentialSubject) : GameCommand
    data class ReissueCredential(override val actor: Actor, override val at: Instant, val subject: CredentialSubject, val expiresAt: Instant) : GameCommand
    data class RecoverParticipation(override val actor: Actor, override val at: Instant, val subject: CredentialSubject, val credentialExpiresAt: Instant) : GameCommand
}
// StartGame は 2 ストリームにまたがるため、GameCommand ではなく startGame 関数の入力として定義する（後述）
```

`displayName` と資格のダイジェスト（`IssuedCredential`）は、コマンドの値として運ばれますが、**イベントには写しません**。アプリケーション層が、同じトランザクションで周辺ストアへ書きます（設計判断 D7）。

#### decide と evolve

```kotlin
fun decideGame(state: GameState, command: GameCommand): Either<GameError, List<GameEvent>> = either {
    when (command) {
        is CreateGame -> {
            ensure(state is NotCreated) { GameError.AlreadyCreated }
            ensure(command.actor is Actor.Anonymous) { GameError.Forbidden("作成は匿名の操作者のみ") }
            listOf(GameCreated(command.gameId, command.joinCode, command.settings,
                command.retentionDays, command.facilitatorCredentialExpiresAt))
        }
        is JoinGame -> {
            val data = state.preparing().bind()                 // 準備中でなければ NotPreparing
            listOf(ParticipantJoined(command.participantId, command.credentialExpiresAt))
        }
        is AssignRole -> {
            val data = state.preparing().bind()
            ensure(command.actor.isFacilitatorOf(data.gameId)) { GameError.Forbidden("割り当ては進行役のみ") }
            val current = ensureNotNull(data.participants[command.participantId]) { GameError.ParticipantNotFound(command.participantId) }
            when (current.role) {
                command.role -> emptyList()                      // 変化なし。履歴に足さない
                null -> listOf(RoleAssigned(command.participantId, command.role))
                else -> listOf(RoleUnassigned(command.participantId, current.role),     // 付け替え = 2 イベント
                               RoleAssigned(command.participantId, command.role))
            }
        }
        // ... 残りのコマンドも同じ形（when は網羅され、追加時にコンパイラが漏れを示す）
    }
}

fun evolveGame(state: GameState, event: GameEvent): GameState = when (event) {
    is GameCreated -> Preparing(GameData.from(event)).at(version = 1)
    is RoleAssigned -> state.updateData { it.assign(event.participantId, event.role) }.bumped()
    is GameStarted -> when (state) {
        is Preparing -> Started(state.data).bumped()
        is NotCreated, is Started -> state.invalid(event)       // decide が作らない列。状態は変えない
    }
    // 全イベントを else なしの when で網羅する。evolve は全域（例外を投げない。M13）
}

/** 不正な遷移（decide が作らない列）。状態を変えずに返す（版も増えない）。検知は再生側が記録する（下記） */
private fun GameState.invalid(@Suppress("UNUSED_PARAMETER") event: GameEvent): GameState = this
```

#### 不変条件

| 不変条件 | 内容 | 根拠 | 違反時の `GameError`（分類） |
| :--- | :--- | :--- | :--- |
| 設定の妥当性 | 最終週 1〜50、需要系列の長さは最終週以上、各値と単価は範囲内。準拠値から変えたら「カスタム」として記録する（導出） | BR-13、BR-14 | `ValidationError`（境界で集める） |
| 作成の一回性 | ストリームが空のときだけ作成できる | FR-01、AC1.1.1 | `AlreadyCreated`（`InvalidState`） |
| 参加の受付 | 準備中の間だけ、参加と割り当てを受け付ける | 状態モデル | `NotPreparing`（`InvalidState`） |
| 役割の割り当て | 1 人の参加者は**同時に 2 つの役割を持たない**。**1 つの役割に複数の参加者を割り当てられる**。別の役割への割り当ては、元の役割から移す付け替え（解除と割り当ての 2 イベント）として扱い、UI で「移します」と明示する（D9。AC1.2.5 の解釈は D9 と未決事項） | FR-16、BR-15、AC1.2.5 | — |
| 開始条件 | 4 役割のそれぞれに、1 人以上が割り当てられている | UC-04、FR-03 | `StartConditionNotMet(missing)`（`RuleViolation`） |
| 観察用の招待 | 参加コードと別の値。失効または期限切れの招待では新しい参加ができない。観察者は役割を持てない | FR-17、BR-17 | `InvitationRevoked`、`InvitationExpired`、`InvitationNotFound` |
| 資格の有効性 | 進行役・参加者・観察者の資格は有効期限と失効を持つ。失効済みを再度失効できない。**失効していない資格は再発行しない**（先に失効させる）。再発行は新しい有効期限を持つ。**失効・再発行の対象は参加者だけ**（進行役自身は対象外）。**復帰は、有効（未失効・期限内）な復帰資格の持ち主自身だけができ、不明・失効・期限切れ・別の主体は、区別しない同じ `Forbidden`**（NF-S12）。資格のコマンドは、準備中と開始後の両方で受け付ける（B5 Step 3） | NFR-06、NF-S4、NF-S12 | `CredentialAlreadyRevoked`・`CredentialNotRevoked`（`InvalidState`）、`Forbidden` |
| 設定の固定 | 開始後は、設定を変更しない。**役割の割り当ては、入れ替え（担当者のいる役割へ、参加済み・未割り当ての参加者を割り当てる）だけを受け付ける**（B5 Step 3.5。下の「役割の入れ替え」）。それ以外の開始後の割り当て（別の役割にいる人の付け替えなど）は変更しない | — | `NotPreparing` |
| 役割の入れ替え | 開始後の入れ替えは、**旧担当者の資格を同じ追記で失効させ**、`session` の役割の写しを同じトランザクションで更新する。旧担当者の履歴と入力者のラベルは残す。資格が失効済みの参加者は、新担当者になれない。同じ役割への割り当て直しは履歴に足さない。詳細は下の「役割の入れ替え」 | H4、NFR-06 | `Forbidden`、`ParticipantNotFound`、`NotPreparing`、`CredentialAlreadyRevoked`、`AlreadyEnded` |
| 権限 | 割り当て（入れ替えを含む）、招待、失効・再発行、開始は進行役だけ | — | `Forbidden` |

#### Game 集約の状態遷移

```plantuml
@startuml
title game ストリームの状態

state "NotCreated" as G0
state "Preparing" as G1
state "Started" as G2

[*] --> G0
G0 --> G1 : GameCreated
G1 --> G1 : ParticipantJoined\nRoleAssigned / RoleUnassigned\nObserverInvited / ObserverInvitationRevoked\nObserverJoined\nCredentialRevoked / CredentialReissued\nParticipationRecovered
G1 --> G2 : GameStarted\n[各役割に 1 人以上]
G2 --> G2 : ObserverInvited / ObserverInvitationRevoked\nObserverJoined\nCredentialRevoked / CredentialReissued\nParticipationRecovered\n役割の入れ替え: ParticipantReplaced\n+ CredentialRevoked + RoleAssigned
@enduml
```

開始後も、観察者の招待と参加、資格の失効・再発行、復帰は受け付けます（プレイ中の観察と、漏れた資格への対応のため）。参加者の追加は受け付けません。**役割の割り当ては、入れ替え（B5 Step 3.5）だけを受け付けます**（`Started` の自己遷移は、`ParticipantReplaced` と `RoleAssigned`。下の「役割の入れ替え」）。

#### 役割の入れ替え（開始後。B5 Step 3.5。形はゲート 1 で決定済み。規則の細部はゲート 3.5 で人が確認する）

開始後に、担当者のいる役割へ、別の参加者を担当させる操作です（担当者の離脱・交代への対応）。**コマンドは新設せず**、既存の `AssignRole`（`PUT /games/{gameId}/participants/{participantId}/role`）を、開始後も受け付けます。**境界は次のとおりです。**

| 状況 | 準備中（B1。変えない） | 開始後（B5 で追加） |
| :--- | :--- | :--- |
| 役割なしの参加者を、空いている役割へ | `RoleAssigned` | **起きない**（開始条件で、4 役割すべてに担当がいる） |
| 役割なしの参加者を、担当者のいる役割へ | `RoleAssigned`（共同担当に加わる） | **入れ替え**（下の列）。担当者は外れる |
| 別の役割にいる参加者を、別の役割へ | `RoleUnassigned` + `RoleAssigned`（付け替え。D9） | `NotPreparing`（従来どおり拒否） |
| すでにその役割にいる参加者を、同じ役割へ | 何も返さない（履歴に足さない。D9） | 何も返さない（同じ） |

準備中と開始後で `decide` の入力が違います。準備中は `game` だけで決まる（`decideGame` のまま）一方、**開始後は `session` の役割の写し（D4）も更新する必要がある**ため、`StartGame` と同じ形の **2 ストリームにまたがる関数**になります。アプリケーション層は、ゲームの状態が準備中なら `decideGame`、開始済みなら下の関数を呼びます（構造の追加。確認必須。Step 3.5.1 の確認点 2）。

```kotlin
data class ReplaceDecision(val game: List<GameEvent>, val session: List<SessionEvent>)

/** AssignRole（開始後）。game と session の両方を読み、両方の期待する版で、同一トランザクションに追記する */
fun assignRoleAfterStart(game: GameState, session: SessionState, command: AssignRole): Either<DomainError, ReplaceDecision> = either {
    val data = game.startedDataOrNull() ?: raise(GameError.NotPreparing)           // 準備中は decideGame の担当（呼び分けはアプリケーション層）
    ensure(command.actor.isFacilitatorOf(data.gameId)) { GameError.Forbidden("割り当ては進行役だけができる") }
    val incoming = ensureNotNull(data.participants[command.participantId]) { GameError.ParticipantNotFound(command.participantId) }
    when {
        incoming.role == command.role -> ReplaceDecision(emptyList(), emptyList())   // 変化なし。履歴に足さない
        incoming.role != null -> raise(GameError.NotPreparing)                       // 別の役割にいる人の付け替えは、開始後は拒否
        else -> {
            ensure(data.credentials.isValid(Participant(command.participantId))) { GameError.CredentialAlreadyRevoked }  // 失効済みの参加者は新担当者になれない
            ensure(session is SessionState.Active || session is SessionState.Paused) { SessionError.AlreadyEnded }
            val outgoing = data.holdersOf(command.role) - command.participantId      // 現在の担当者全員（ParticipantId の順）
            ReplaceDecision(
                game = outgoing.flatMap { listOf(ParticipantReplaced(it, command.role, replacedBy = command.participantId),
                                                  CredentialRevoked(Participant(it))) } +
                       RoleAssigned(command.participantId, command.role),
                session = listOf(RoleHolderReplaced(command.role, removed = outgoing.toSet(), added = command.participantId)),
            )
        }
    }
}
```

**規則**（`assignRoleAfterStart`）:

1. **権限は進行役だけ。** 判定順は、権限 → 参加者の存在（`ParticipantNotFound`）→ 変化なし（イベントなし）→ 別の役割にいる人（`NotPreparing`）→ 資格の失効（`CredentialAlreadyRevoked`。新しい `code` は足さない。理由は区別しない）→ 終了（`session.already_ended`）。権限のない人に、参加者の有無や状態を知らせない。
2. **入れ替えの条件**は、割り当て先の参加者が「**参加済みで役割を持たず、資格が有効**」なことだけ。対象の役割の担当者は、開始条件（各役割に 1 人以上）と、担当者が入れ替えでしか外れないことから、開始後は常に 1 人以上いる（`outgoing` は空にならない）。
3. **担当者が複数いる役割**（共同担当）は、**現在の担当者全員**が外れる。準備中の共同担当の追加（B6 の共同入力の前提）とは別の操作で、開始後に担当者を「足す」ことは、未決事項のとおり受け付けない。
4. **旧担当者**には、`ParticipantReplaced`（外れた事実。`replacedBy` を持つ）と `CredentialRevoked`（資格の自動失効）の 2 イベントを、**同じ追記で**返す。旧担当者の `ParticipantEntry.role` は null になる（`evolve`）。**参加者の行・表示名・過去の入力・入力者のラベルは消さない**（`DecisionSaved.editor` は旧担当者の `participantId` のまま。表示名は `display_profiles` に残る）。
5. **当週にすでに保存された意思決定は、役割に属する**ため、新担当者が引き継ぐ（`decisions[role]`・`decisionVersions[role]` は変えない）。新担当者は、現在の版で保存し直せる。旧担当者の保存の再送は、資格が失効しているので、認証の段階で 403（ADR-004。冪等記録の照合の前）。
6. **`session` の写しの更新**: `SessionData.assignments[role]` から旧担当者を外し、新担当者を入れる（`RoleHolderReplaced`）。`session` は `game` を読まず、写しだけで操作者の役割を確認する（D4）ので、写しが更新されないと、新担当者が保存できない。`session` が進行中・一時停止中のとき更新し、終了後は拒否する（`AlreadyEnded`）。
7. **ブラウザセッションの失効**（H2 案 A）: アプリケーション層が、`CredentialRevoked` を追記する**同じトランザクション**で、対象の参加者の `credentials.revoked_at` を更新し、`browser_sessions` の行を**削除**する（手動の失効〔`RevokeCredential`〕と同じ処理を、イベントの種類で呼ぶ。入れ替え専用の処理は持たない）。復帰資格（`credentials`）の行は残る（履歴と失効の痕跡のため）。
8. **ロビーの投影**: `ParticipantReplaced` で、旧担当者の `lobby_participants.role` を NULL にし、入れ替えられたことを示す印（`replaced_at`）を付ける。**印の列は、現在の Kotlin 版のスキーマに無い**（[データモデル](./data-model.md)の「役割の入れ替え」。スキーマ変更で、確認必須。人の判断）。

**分類**: `ParticipantReplaced` は、旧担当者の事実（外れた・誰に引き継いだか）、`CredentialRevoked` は資格の事実、`RoleAssigned` は新担当者の事実、`RoleHolderReplaced`（`session`）は役割の写しの更新、と**事実ごとに 1 イベント**にします。1 つの大きなイベントにまとめない理由は、`CredentialRevoked` を手動の失効と同じ形に保ち、`credentials` の更新を共通にするためです。

**不採用の代替**: (1) 専用のコマンドと経路（`POST …/roles/{role}/replace`）: 準備中の付け替えと同じ入口を使えば、画面と契約が増えない（ゲート 1 の決定）。(2) 入れ替えで旧担当者の行を物理削除: 履歴と入力者のラベルが失われる。(3) `game` だけに `RoleAssigned` を追記し、`session` の写しは更新しない: 新担当者が保存できず、AC3.2.5 の受入シナリオを満たさない。(4) 旧担当者を `RoleUnassigned` で「役割なし」に戻す（`ParticipantReplaced` を持たない）: スキーマ変更は要らないが、ロビーが旧担当者を「割り当て待ち」の参加者と区別できない（Step 3.5.1 の確認点 1 の案 B）。

### Session 集約（進行）

ストリームは `session`。1 ゲームにつき 1 本で、開始（`SessionStarted`）で始まります。集約は、週、4 役割の状態、現在の意思決定、確定方式、役割の割り当ての写しを所有します。**週結果の履歴は状態に持ちません**（投影の責務。状態は次の週を決めるのに必要な最小限にします）。

#### State

```kotlin
sealed interface SessionState {
    val version: StreamVersion

    data object NotStarted : SessionState
    data class Active(val data: SessionData) : SessionState
    data class Paused(val data: SessionData) : SessionState
    data class Ended(val data: SessionData) : SessionState
}

data class SessionData(
    val gameId: GameId,
    val settings: GameSettings,                           // 開始時の写し
    val assignments: RoleMap<Set<ParticipantId>>,         // 開始時の写し（開始後は、役割の入れ替え RoleHolderReplaced だけが変える）
    val week: Week,
    val roleStates: RoleMap<RoleState>,
    val decisions: Map<Role, DecisionEntry>,              // 当週に保存された意思決定。確定でクリア
    val decisionVersions: RoleMap<DecisionVersion>,       // 当週の版。確定で 0 に戻す
    val commitMode: CommitMode,
)
data class DecisionEntry(val quantity: Quantity, val version: DecisionVersion, val editor: Editor)
```

#### Command

```kotlin
sealed interface SessionCommand : Command {
    data class PauseSession(override val actor: Actor, override val at: Instant) : SessionCommand
    data class ResumeSession(override val actor: Actor, override val at: Instant) : SessionCommand
    data class EndSession(override val actor: Actor, override val at: Instant) : SessionCommand
    data class SaveDecision(override val actor: Actor, override val at: Instant, val role: Role,
        val requestedWeek: Week,                       // 画面が表示している週。確定後の古い画面からの保存を区別する
        val quantity: Quantity, val expectedDecisionVersion: DecisionVersion) : SessionCommand
    data class SubmitProxyDecision(override val actor: Actor, override val at: Instant, val role: Role,
        val requestedWeek: Week,                       // 画面が表示している週。確定後の古いコンソールからの代理入力を区別する
        val quantity: Quantity) : SessionCommand       // 意思決定の版は要求しない（進行役の最終決定）。保存後の版は 1 増やす
    data class CommitWeek(override val actor: Actor, override val at: Instant,
        val requestedWeek: Week,                       // 確定しようとしている週
        val basis: RoleMap<DecisionVersion>) : SessionCommand   // 確定の根拠にした、各役割の意思決定の版
    data class SetCommitMode(override val actor: Actor, override val at: Instant, val mode: CommitMode) : SessionCommand
}
// SessionStarted は startGame が生成する（SessionCommand に開始は無い）
```

#### decide と evolve（自動確定を含む）

自動確定は、`decide` が **1 回のコマンドから複数のイベントを返す**ことで表します。ES では、「最後の意思決定の保存と週確定が同じトランザクション」は、追記が 1 回であることと同じです（[ガイド §7.4](../../reference/関数型プログラミングガイド_Kotlin編.md) の複数イベントの例、ADR-008）。

```kotlin
fun decideSession(state: SessionState, command: SessionCommand): Either<SessionError, List<SessionEvent>> = either {
    when (command) {
        is SaveDecision -> {
            val data = state.active().bind()                        // 進行中でなければ NotActive
            ensure(command.actor.isAssignedTo(command.role, data.assignments)) { SessionError.Forbidden("その役割の参加者だけ") }
            ensure(command.requestedWeek == data.week) {
                SessionError.WeekAdvanced(command.requestedWeek, data.week)   // 共同入力の競合（DecisionConflict）とは別の分類
            }
            val current = data.decisionVersions[command.role]
            ensure(command.expectedDecisionVersion == current) {
                SessionError.DecisionConflict(command.role, latest = data.decisions[command.role])  // 最新値と最後の保存者を返す
            }
            val saved = DecisionSaved(data.week, command.role, command.quantity, current.next(), command.actor.asEditor())
            val after = evolveSession(state, saved)
            listOf(saved) + autoCommitEvents(after, command)         // AUTO かつ 4 役割が揃えば WeekCommitted（+ SessionEnded）
        }
        is SubmitProxyDecision -> {
            val data = state.activeOrPaused().bind()                // 一時停止中も受け付ける（UC-09: 停止 → 代理入力 → 再開）
            ensure(command.actor.isFacilitator(data.gameId)) { SessionError.Forbidden("代理入力は進行役のみ") }
            ensure(command.requestedWeek == data.week) {
                SessionError.WeekAdvanced(command.requestedWeek, data.week)
            }
            val proxy = ProxyDecisionSubmitted(data.week, command.role, command.quantity,
                data.decisionVersions[command.role].next(), command.actor.asEditor())
            val after = evolveSession(state, proxy)
            // Active のときだけ自動確定を判定する。Paused 中は確定せず、再開時（または手動確定）に判定する
            listOf(proxy) + autoCommitEvents(after, command)
        }
        is CommitWeek -> {
            val data = state.active().bind()
            ensure(command.actor.isFacilitator(data.gameId)) { SessionError.Forbidden("確定は進行役のみ") }
            ensure(command.requestedWeek == data.week) {                       // 判定順 1: 週が違う
                SessionError.WeekAdvanced(command.requestedWeek, data.week)
            }
            ensure(command.basis == data.decisionVersions) {                   // 判定順 2: 週は同じで、入力が変わった
                SessionError.DecisionsChanged(data.week, current = data.decisions)  // 現在の値と保存者を返す
            }
            commitEvents(data, CommitKind.MANUAL).bind()             // 揃っていなければ IncompleteDecisions
        }
        // ... 他のコマンド
    }
}

/** 確定のイベント列。simulateWeek は decide の中で呼ばれる純粋関数 */
private fun Raise<SessionError>.commitEvents(data: SessionData, kind: CommitKind): List<SessionEvent> {
    val decisions = data.completeDecisions() ?: raise(SessionError.IncompleteDecisions(data.missingRoles()))
    val outcome = simulateWeek(data.settings, data.week, data.roleStates, decisions)
    val committed = WeekCommitted(data.week, kind, decisions, outcome.results, outcome.nextStates, contributors = 4)
    return if (data.week == data.settings.finalWeek) listOf(committed, SessionEnded(EndReason.FINAL_WEEK))
           else listOf(committed)
}

fun evolveSession(state: SessionState, event: SessionEvent): SessionState = when (event) {
    // 以下のイベントは、Active / Paused 以外の状態では state.invalid(event)（`updateData` は Active / Paused だけに適用する）
    is DecisionSaved -> state.updateData { it.withDecision(event) }.bumped()
    is WeekCommitted -> state.updateData {
        it.copy(roleStates = event.nextStates,                     // イベントの値をそのまま採用（再計算しない）
                week = if (it.week == it.settings.finalWeek) it.week else it.week.next(),
                decisions = emptyMap(), decisionVersions = RoleMap.all(DecisionVersion.ZERO))
    }.bumped()
    is SessionEnded -> when (state) {
        is Active -> Ended(state.data).bumped()
        is Paused -> Ended(state.data).bumped()
        is NotStarted, is Ended -> state.invalid(event)          // decide が作らない列。状態は変えない
    }
    // 全イベントを else なしの when で網羅する。強制キャスト（as、as?）は使わない（M13、ガイド §9.6）
}
```

**`evolve` の全域化と `InvalidTransition`（M13）。** `evolveGame` と `evolveSession` は、`as` / `as?` の連鎖を使わず、状態とイベントの組を else なしの `when` で網羅します（`ClassCastException` でそのストリームのコマンドが止まるのを避けるため）。`decide` が作らない列（例: `NotStarted` への `DecisionSaved`）が来たときは、**状態を変えずに返し**、`InvalidTransition(streamType, stateName, eventType)` を検知として記録します（ログとメトリクス。設計上は起きないので、起きたら不具合かデータの破損として運用が調べる）。`evolve` 自体は純粋に保ちます。有効なイベントは必ずストリームの版を 1 増やすので、**再生側（`replayGame`・`replaySession`）が、`evolve` の前後で版が増えていないことを不正な遷移として検出**し、記録します（`InvalidTransition(streamType, stateName, eventType)` を `Replayed` に集める。**B1 の実装では、純粋関数なので `domain` に置き、永続化のアダプターが呼ぶ**。状態名・イベント名はクラスの単純名。変更 #28）。「`decide` が作る列だけが `evolve` に来る」ことは、**性質テスト**（有効なコマンド列を `decide` と `evolve` で回し、`InvalidTransition` が 1 件も出ない）で守ります（[テスト戦略](./test-strategy.md)）。

`evolveSession` は `WeekCommitted` の `nextStates` をそのまま採用し、`simulateWeek` を呼び直しません（設計判断 D5）。

`autoCommitEvents(after, command)` は、`after` が `Active` で、確定方式が `AUTO` で、4 役割が揃っているときだけ `commitEvents` の結果を返し、それ以外は空の列を返します。`Paused` の `after` では常に空です。`SetCommitMode(AUTO)` も、`Paused` 中は確定方式の変更だけを行い、確定は再開時に判定します。

`SaveDecision`（参加者）と `SubmitProxyDecision`（進行役）は、どちらも「保存のイベント + 自動確定のイベント」を 1 回の追記で返します。違いは、`SaveDecision` が `Active` だけで受け付け、意思決定の版を要求するのに対し、`SubmitProxyDecision` は `Active` と `Paused` で受け付け、版を要求しない点です。

#### 不変条件

| 不変条件 | 内容 | 根拠 | 違反時の `SessionError`（分類） |
| :--- | :--- | :--- | :--- |
| 意思決定の条件 | 参加者の `SaveDecision` は進行中のときだけ、0〜上限の整数を、役割ごとに 1 件保存できる。**一時停止中の `SaveDecision` は拒否する**。進行役の代理入力は例外で、一時停止中も受け付ける（下の「代理入力」） | BR-10 | `NotActive`（未開始）、`Paused`（停止中）、`AlreadyEnded`（いずれも `InvalidState`） |
| 保存回数の上限 | 同じ週に、同じ役割へ保存できるのは **9 回まで**（参加者の保存と進行役の代理入力を合わせて数える）。確定で数え直す。**回数は意思決定の版と同じ**（保存のたびに 1 増え、確定で 0 に戻る）ので、別の項目を持たず `decisionVersions[role] < 9` で判定する。判定順は、権限 → 週（`WeekAdvanced`）→ 版（`DecisionConflict`）→ 上限 | NF-C8 | `SaveLimitReached`（`InvalidState`） |
| 共同入力 | 同じ役割の意思決定は、1 つの値と 1 つの**意思決定の版**を、共同担当で共有する。版が古い保存は拒否し、**最新値と最後の保存者**を返す（変更を黙って失わない） | FR-16、BR-15 | `DecisionConflict(role, latest)`（`Conflict`） |
| 代理入力 | 進行役だけが任意の役割へ入力できる。**進行中と一時停止中の両方で受け付ける**（UC-09、AC3.1.1: 停止 → 代理入力 → 再開）。`requestedWeek` を持ち、現在の週と違えば `WeekAdvanced`。入力値、操作者、時刻をイベントに残す。意思決定の版は要求しないが 1 増やすので、古い版を持つ参加者の保存は拒否される。一時停止中の代理入力では自動確定しない | FR-15 | `Forbidden`、`WeekAdvanced`（`Conflict`）、`AlreadyEnded` / `NotStarted`（`InvalidState`） |
| 役割の確認 | 保存できるのは、`SessionStarted` の割り当ての写し（**入れ替え後は、`RoleHolderReplaced` で更新した写し**）に含まれる参加者だけ。観察者は常に拒否 | FR-04、FR-17 | `Forbidden` |
| 役割の入れ替え | `RoleHolderReplaced` は、進行中・一時停止中の `session` に、`game` の入れ替え（`ParticipantReplaced` など）と**同じトランザクション**で追記する（`assignRoleAfterStart`）。`decideSession` のコマンドは増やさない。当週の意思決定と版は変えない | H4 | 終了後は `AlreadyEnded`（`InvalidState`） |
| 週確定の条件 | 4 役割の意思決定が揃うまで確定できない | BR-12 | `IncompleteDecisions(missing)`（`RuleViolation`） |
| 週確定の一回性 | `CommitWeek(requestedWeek, basis)` は、次の順で判定する。(1) 週が違えば `WeekAdvanced`。(2) 週が同じで、`basis` が現在の各役割の意思決定の版と違えば `DecisionsChanged`（現在の値と保存者を返す）。`session` ストリームの版は前提にしない（共同担当が保存し直しただけで、事実と違う「すでに確定されています」にならない）。再送は、アプリケーション層の冪等記録が同じ結果を返す | FR-09 | `WeekAdvanced`、`DecisionsChanged`（`Conflict`） |
| 週確定の結果 | **役割別の週結果**（需要、出荷、発注、在庫、受注残、費用）と次週の役割状態を、1 つのイベントに含める | FR-13、FR-14 | — |
| 自動確定 | 確定方式が `AUTO` で、進行中のときだけ、**最後の意思決定を保存するコマンドの `decide` が、保存と確定のイベントを一度に返す**。対象のコマンドは `SaveDecision` と `SubmitProxyDecision`（進行中）。一時停止中は、代理入力でも `SetCommitMode(AUTO)` でも確定しない。再開時に、揃っていれば確定する（`SetCommitMode(AUTO)` を一時停止中に行った場合も、確定せず再開時に判定する）。進行中に `AUTO` へ変更して、すでに揃っていれば確定する | FR-18、BR-16 | — |
| 終了 | 最終週を確定すると、同じ `decide` が `SessionEnded` を返す。終了後は、入力と確定を拒否する | 状態モデル | `AlreadyEnded`（`InvalidState`） |
| 権限 | 意思決定は、その役割の参加者だけ。確定、停止、再開、終了、確定方式の変更は進行役だけ | — | `Forbidden` |
| 非負・保存則 | 在庫と受注残は負にならない。確定の前後で、出荷数が下流の配送待ち行列へ入る | FR-06、BR-05〜BR-08 | （`simulateWeek` の性質テスト） |

自動確定が保存と確定を**1 回の追記**で行うため、「入力がそろったあと、確定の前に、別の人が変更する」隙間は生じません。手動の確定と自動確定が同時に起きても、2 回目の追記は期待するストリームの版が古く（楽観的並行制御）、再読み込みすると状態が進んでいるので、確定は一度だけです。

#### Session 集約の状態遷移

```plantuml
@startuml
title session ストリームの状態

state "NotStarted" as S0
state "Active（進行中）" as S1
state "Paused（一時停止）" as S2
state "Ended（終了）" as S3

[*] --> S0
S0 --> S1 : SessionStarted\n（startGame が追記）
S1 --> S1 : DecisionSaved / ProxyDecisionSubmitted\n（AUTO で揃えば WeekCommitted も）\nWeekCommitted [最終週でない]\nAutoCommitChanged\nRoleHolderReplaced（役割の入れ替え）
S1 --> S2 : SessionPaused
S2 --> S1 : SessionResumed\n（AUTO かつ揃っていれば WeekCommitted も）
S2 --> S2 : AutoCommitChanged\nProxyDecisionSubmitted\n（進行役の代理入力。確定しない）\nRoleHolderReplaced（役割の入れ替え）
S1 --> S3 : WeekCommitted + SessionEnded [最終週]\nSessionEnded（進行役の終了）
S2 --> S3 : SessionEnded
S3 --> [*]
@enduml
```

### 2 ストリームにまたがる StartGame

開始は、`game` ストリームに `GameStarted`、`session` ストリームに `SessionStarted` を**同一トランザクションで**追記する、唯一のコマンドです。`game` と `session` の両方を読み、両方の期待する版を持って追記します（[ガイド §7.6](../../reference/関数型プログラミングガイド_Kotlin編.md) の複数ストリームのコマンド）。

```kotlin
data class StartDecision(val game: List<GameEvent>, val session: List<SessionEvent>)

// B1 の実装: StartError は作らず、既存の GameError / SessionError を Either<DomainError, StartDecision> で返す（型の重複を避ける）
fun startGame(game: GameState, session: SessionState, command: StartGame): Either<DomainError, StartDecision> = either {
    val data = game.dataOrNull() ?: raise(GameError.NotPreparing)         // 未作成だけ NotPreparing（開始済みは下の AlreadyStarted）
    ensure(command.actor.isFacilitatorOf(data.gameId)) { GameError.Forbidden("開始は進行役のみ") }   // 権限を開始済みの検査より先に
    ensure(game is GameState.Preparing && session is SessionState.NotStarted) { SessionError.AlreadyStarted }
    val assignments = data.roleAssignments()                       // RoleMap<Set<ParticipantId>>
    val missing = Role.entries.filter { assignments[it].isEmpty() }
    ensure(missing.isEmpty()) { GameError.StartConditionNotMet(missing) }
    StartDecision(
        game = listOf(GameStarted(data.gameId)),
        session = listOf(SessionStarted(data.gameId, data.settings, assignments, KitPreset.initialStates(data.settings.demand), data.settings.commitMode)),
    )
}
```

二重の開始は、`session` ストリームの版 1 への追記が重複するため、片方が必ず失敗します（開始の一回性）。失敗側は再読み込みして `AlreadyStarted`（`session.already_started`、`InvalidState`）を得ます。**判定順は、権限 → 開始済み → 開始条件です**（B1 の実装。権限のない人に、開始済みかどうかを知らせない）。「準備中でなければ先に `NotPreparing`」とはせず、未作成のゲームだけが `NotPreparing`、開始済みのゲームは `AlreadyStarted` を返します。

### 週次計算（simulateWeek）

`simulateWeek` は、永続化・時刻・通信・認可に依存しない**純粋関数**です。`decide` の内部から呼ばれ、結果は `WeekCommitted` に**事実として固定**されます。

```kotlin
data class WeekOutcome(val results: RoleMap<RoleWeekResult>, val nextStates: RoleMap<RoleState>)

fun simulateWeek(
    settings: SimulationSettings,    // 最終週、需要系列、費用方針（B1。`GameSettings.simulation()` が作る。遅延は待ち行列の長さで表す）
    week: Week,
    states: RoleMap<RoleState>,      // 前週末の断面
    decisions: RoleMap<Quantity>,    // 4 役割の当週の発注数または生産要請数
): WeekOutcome
```

| 項目 | 内容 |
| :--- | :--- |
| 入力 → 出力 | 前週の断面、4 役割の意思決定、設定 → 次週の断面、役割別の週結果。**次週の断面（`nextStates`）は、次週に処理する入荷（`arrivals`）と次週の受注（`orders`。小売店は `settings.demand[week + 1]`）まで含む**。最終週では次週が無いので 0 とする（M2） |
| 規則の正本 | 12 ステップと遅延（BR-02〜BR-09）。利用可能量 = 前週末在庫 + 当週入荷。充足対象 = 前週末受注残 + 当週受注。出荷 = 両者の小さい方。週末在庫 = `max(0, 利用可能量 - 充足対象)`、週末受注残 = `max(0, 充足対象 - 利用可能量)`。週次費用 = 週末在庫 × 在庫単価 + 週末受注残 × 受注残単価 |
| 全域性 | 入力の型（`RoleMap`、`Quantity`、`Week`）が検証済みなので、`Either` を返さない（失敗しない） |
| 需要 | 顧客需要は、小売店にだけ与える。**当週の需要は、前の週の確定が `nextStates` の小売店の `orders` に入れた値**（第 1 週は `initialStates`）。小売店は自分の `role_current_states` の行から当週の需要を読み、需要系列（進行役専用の `game_settings`）は読まない（BR-11、AC2.1.1）。他の役割の受注は、下流の注文が注文遅延を経て届いた値（同じく `orders`） |
| 検証 | 既知の系列の golden test、性質テスト（在庫・受注残が非負、出荷が利用可能量を超えない）、**計算と事実の一致**（`fold(evolve)` の結果が、イベントのペイロードと `simulateWeek` を直接回した結果の両方と一致する。D5）。[ガイド §8.3](../../reference/関数型プログラミングガイド_Kotlin編.md)。再生に関する 3 つの性質の区別は下記 |

規則の詳細（12 ステップの順序、待ち行列の前進）は beer-game2 と同じで、本書は新しい規則を加えません。決定論性は `simulateWeek` が乱数・時計を持たないことで保たれます（NFR-01）。

#### 再生に関する 3 つの性質

「再生」（`fold(evolve)`）に関する検証は、次の 3 つの別の性質に分けます。旧称の「再生の同値性」は使いません。

| 性質 | 内容 | 検証の場 |
| :--- | :--- | :--- |
| (a) 永続化往復の同値性 | コマンド実行中のメモリ上の状態 = DB から読んだイベントを再生した状態（シリアライズ、アップキャスト、版の順序を通る） | 統合テスト（実 DB） |
| (b) 計算と事実の一致 | `fold(evolve)` の結果 = イベントのペイロード（`nextStates` など）と `simulateWeek` を直接回した結果（D5） | 単体・性質テスト |
| (c) 投影の整合 | `fold(evolve)` の結果と投影の行の一致 | 運用の日次の検査（[運用要件](./operation.md)） |

「1 件ずつ `evolve` した結果と `fold(evolve)` の結果の一致」は性質に含めません（`replay` が `fold(evolve)` そのものなので、実装に関係なく成り立ちます）。

### RetentionSaga（プロセスマネージャー）

期限に達したゲームを削除し、実行結果の証跡だけを残す手続きです。**ES のストリームにはせず、状態を持つプロセスマネージャー**として扱います（設計判断 D8）。状態遷移は純粋な `decide` / `evolve` で表し、永続化は [データモデル](./data-model.md) の `deletion_runs` ほか（状態の行）に置きます。

```kotlin
sealed interface RetentionState {
    data object Pending : RetentionState
    data class InProgress(val attempt: Int) : RetentionState
    data class Failed(val attempt: Int, val nextAttemptAt: Instant, val failureCode: String) : RetentionState
    data object Completed : RetentionState
}
sealed interface RetentionCommand { /* StartDeletion, RecordFailure(code, now), RecordCompletion */ }
sealed interface RetentionEvent  { /* DeletionStarted, DeletionFailed, DeletionCompleted */ }
```

| 不変条件 | 内容 |
| :--- | :--- |
| 一度だけ | 完了後は、同じゲームの削除を開始できない |
| 再試行 | 失敗は最大 5 回、指数バックオフで再試行する。続けて失敗したら通知する（ADR-007） |
| 完了の定義 | **`game_roots` の削除（全データの連鎖削除）が成功したとき**だけ完了とする。半分の削除を完了としない |
| 網羅 | 削除後に、ゲームの ID を含む行が、どの表にも残らない（NFR-07、AC5.1.4） |

**B11 の実装（`RetentionSaga.kt`。承認は未取得）。** 状態に `Abandoned(attempt, failureCode)`（5 回目の失敗の後。永続化は `FAILED` で次の試行の時刻が無い）を足し、`InProgress` に貸出の期限（`leaseUntil`。停止で取り残された試行を、期限の後に次の試行として再開する）を持たせた。`decide(state, command)` は `Either<RetentionRejection, RetentionEvent>`（拒否は `AlreadyCompleted`・`RetriesExhausted`・`NotYetDue`・`NotInProgress`）。`evolve(event)` は、イベントが遷移の先を決めるので、前の状態を取らない。バックオフは 5 分 × 2^(試行-1) に、呼び出し側が引いた揺らぎを足す（ドメインは乱数・時計を読まない）。保持方針 `RetentionPolicy` は `starting(days, startsAt)` で削除期限を求め、`Projections.retentionPolicies`（`GameCreated` の投影）が `retention_policies` に書く。

## ドメインイベント

> **コードから生成した一覧**: [イベント一覧（生成）](./generated/events.md)（ID・イベント・ストリーム・条件・ペイロードの項目・購読する投影）。下の表は、意図・発生条件の詳細を手で書いたもので、**ID と名前が生成物と一致しないと、試験 `LivingDocumentationSpec` が失敗する**（変更の表 40）。

すべてのイベントは、封筒（`EventEnvelope`）に、ストリームの版、スキーマ版、操作者（種別と ID）、相関 ID、コマンド ID、発生時刻を持ちます。**イベントそのものが監査の記録**です（専用の別テーブルは作りません。ADR-008）。表示名と資格の値はペイロードに含めません。

### game ストリーム

| ID | イベント | 発生条件（コマンド） | ペイロード |
| :--- | :--- | :--- | :--- |
| EV-G01 | `GameCreated` | `CreateGame`。ストリームが空 | `gameId`、`joinCode`、`settings`（最終週、需要系列、初期条件、費用方針、遅延、公開範囲、確定方式、種別 `Kit`/`Custom` と変更項目）、`retentionDays`、`facilitatorCredentialExpiresAt` |
| EV-G02 | `ParticipantJoined` | `JoinGame`。準備中 | `participantId`、`credentialExpiresAt` |
| EV-G03 | `RoleAssigned` | `AssignRole`。進行役、役割が変わる（準備中。**開始後は入れ替えの新担当者**。B5） | `participantId`、`role` |
| EV-G04 | `RoleUnassigned` | `UnassignRole`、または `AssignRole` による付け替え（解除の側） | `participantId`、`role`（解除前の役割） |
| EV-G05 | `ObserverInvited` | `InviteObserver`。進行役 | `invitationId`、`expiresAt` |
| EV-G06 | `ObserverInvitationRevoked` | `RevokeObserverInvitation`。進行役、有効な招待 | `invitationId` |
| EV-G07 | `ObserverJoined` | `JoinAsObserver`。有効で期限内の招待 | `observerId`、`invitationId`、`credentialExpiresAt` |
| EV-G08 | `CredentialRevoked` | `RevokeCredential`。進行役、失効していない参加者の資格（期限切れでも可） | `subject`（`kind`: FACILITATOR / PARTICIPANT / OBSERVER、`id`。B5 は PARTICIPANT だけが対象） |
| EV-G09 | `CredentialReissued` | `ReissueCredential`。進行役、**失効した**参加者の資格 | `subject`、`expiresAt` |
| EV-G10 | `ParticipationRecovered` | `RecoverParticipation`。有効な復帰資格 | `subject`（FACILITATOR / PARTICIPANT）、`credentialExpiresAt`（復帰資格を更新した新しい期限） |
| EV-G11 | `GameStarted` | `StartGame`。進行役、準備中、各役割に 1 人以上 | `gameId` |
| EV-G12 | `ParticipantReplaced`（**提案。ゲート 3.5 で人が確認する**） | `AssignRole`（開始後の入れ替え）。進行役、開始後、旧担当者ごとに 1 件。`CredentialRevoked`（同じ参加者）と同じ追記 | `participantId`（外れた旧担当者）、`role`（外れた役割）、`replacedBy`（引き継いだ新担当者の `participantId`） |
| EV-G13 | `AutoPlayerAssigned` | `CreateExperience`（体験。B17）。人の立場以外の役割ごとに 1 件。一次卸は常に `PassThrough`。みんなで体験（B18）では、`CreateExperienceRoom` で一次卸の 1 件、`StartGame` で人のいない立場ごとに 1 件 | `role`、`policy`（`PassThrough`、または `RestoreInventory` の `target`・`adjustPercent`） |

### session ストリーム

| ID | イベント | 発生条件（コマンド） | ペイロード |
| :--- | :--- | :--- | :--- |
| EV-S01 | `SessionStarted` | `StartGame`（`game` ストリームの `GameStarted` と同一トランザクション） | **`gameId`**（`session` の識別子でもある。`SessionData.gameId` を `evolve` が作るために必要。封筒の `gameId` は `evolve` に渡らない）、`settings`（設定の写し）、`assignments`（`RoleMap<Set<ParticipantId>>` の写し）、`initialStates`（`RoleMap<RoleState>`）、`commitMode` |
| EV-S02 | `SessionPaused` | `PauseSession`。進行役、進行中 | なし |
| EV-S03 | `SessionResumed` | `ResumeSession`。進行役、一時停止中 | なし |
| EV-S04 | `SessionEnded` | `EndSession`（進行役）、または最終週の `WeekCommitted` と同じ `decide` | `reason`（`FINAL_WEEK` / `FACILITATOR`） |
| EV-S05 | `DecisionSaved` | `SaveDecision`。進行中、その役割の参加者、意思決定の版が一致 | `week`、`role`、`quantity`、`decisionVersion`（保存後の版）、`editor`（`participantId`）、`submittedRoleCount`（保存後に入力済みの役割数。投影 `SessionOverview` 用。M3） |
| EV-S06 | `ProxyDecisionSubmitted` | `SubmitProxyDecision`。進行役、進行中**または一時停止中**、`requestedWeek` が現在の週と一致 | `week`、`role`、`quantity`、`decisionVersion`（保存後の版）、`editor`（進行役）、`submittedRoleCount`（同上）。入力値・操作者・時刻（封筒）を残す（FR-15） |
| EV-S07 | `AutoCommitChanged` | `SetCommitMode`。進行役 | `mode`（`MANUAL` / `AUTO`） |
| EV-S08 | `WeekCommitted` | `CommitWeek`（進行役、進行中、4 役割が揃う、週が一致し、`basis` が現在の意思決定の版と一致）、または `AUTO` の進行中に `SaveDecision` / `SubmitProxyDecision` / `ResumeSession` / `SetCommitMode` が揃った状態を作った場合（一時停止中の代理入力と `SetCommitMode` は確定しない） | `week`、`commitKind`（`MANUAL` / `AUTO`）、`decisions`（`RoleMap<Quantity>`、確定した発注）、`results`（`RoleMap<RoleWeekResult>`）、`nextStates`（`RoleMap<RoleState>`）、`contributors`（寄与者数。現在は 4 役割） |

| EV-S09 | `RoleHolderReplaced`（**提案。ゲート 3.5 で人が確認する**） | `AssignRole`（開始後の入れ替え。`game` の `ParticipantReplaced` などと同一トランザクション）。進行中または一時停止中 | `role`、`removed`（外れた旧担当者の `Set<ParticipantId>`）、`added`（新担当者の `ParticipantId`）。`SessionData.assignments[role]` を更新する |
| EV-S10 | `CommitModeChanged`（**B8 の提案。人の確認待ち**） | `SetCommitMode`（進行役。進行中または一時停止中） | `commitMode`（`MANUAL`／`AUTO`）。`SessionData.commitMode` を更新する。有効にしたとき、進行中で 4 役割がそろっていれば、同じ追記で `WeekCommitted`（`AUTO`）を足す |
| EV-S11 | `RoleSwitchedToAuto` | `SwitchRoleToAuto`（体験。B18）。進行役、体験のゲーム、進行中または一時停止中、人の立場で最後の 1 つではない。残りの人の入力がそろっていれば、同じ追記で `WeekCommitted`（`AUTO`）を足す | `role`、`policy`（設定の `autoPolicy`）、`fromWeek`（その週の確定から自動の発注を使う。切り替えの履歴の正本） |

`RoleWeekResult` は、受注（需要）、出荷、発注、週末在庫、週末受注残、週次費用、累積費用を持ちます。`WeekCommitted` は 1 件で、1 週の事実のすべてを含みます。

### beer-game2 のイベントとの対応

beer-game2 のイベントの名称は、すべて維持しました。変更は、`ParticipantJoined` と `ObserverJoined` から表示名と資格の値を除いたこと、および `GameEnded` を持たないことです（設計判断 D2）。

## 投影（読み取りモデル）

投影は、イベント 1 件から読み取り用の**行の変更の列**を作る**純粋関数**です（M12）。永続化（SQL）は境界の責務です。

```kotlin
/** 行の変更。表と主キーと値だけを持つ。SQL は知らない */
sealed interface RowChange {
    val table: ProjectionTable
    val key: RowKey
    data class Upsert(override val table: ProjectionTable, override val key: RowKey, val values: Map<Column, Value>) : RowChange
    data class Delete(override val table: ProjectionTable, override val key: RowKey) : RowChange
}

/** 投影 1 本の形。イベントのペイロードだけから行の変更を作る。他の投影の行を読まない */
fun interface Projection {
    fun project(event: EventEnvelope<DomainEvent>): List<RowChange>
}

/** CQRS の読み取り側。ストリーム全体の変更を順に集めれば、投影を作り直せる（再構築・検証用） */
fun Projection.replay(events: List<EventEnvelope<DomainEvent>>): List<RowChange> =
    events.flatMap { project(it) }
```

- **投影は他の投影を読みません。** イベントのペイロード（`WeekCommitted` なら `results`、`nextStates` など）だけから行の変更を作るので、再構築で表を作る順序に依存しません。
- **1 件の `WeekCommitted` が、複数の表の変更を返せます**（`week_commits`、`week_role_results`、`week_team_totals`、`role_current_states`、`current_decisions`、`session_overview`）。
- 変更の適用（`INSERT ... ON CONFLICT`、`DELETE`）と、複数の行を更新する順序（[データモデル](./data-model.md) のロック順序）は、境界の責務です。

投影の更新は、イベントの追記と**同じトランザクション**で行います（同期投影。[データモデル](./data-model.md) の設計判断）。投影はいつでも、イベントの再生で作り直せます。

| 投影 | 購読するイベント | 内容 | 閲覧できる人 |
| :--- | :--- | :--- | :--- |
| `GameOverview` | `GameCreated`、`GameStarted`、`SessionEnded`、`AutoCommitChanged` | ゲームの状態（準備中 / 開始済み / 終了）、最終週、確定方式、設定の種別と変更項目。**参加コードは持たない**（M1） | ゲームの参加者・進行役・観察者 |
| `GameJoinCodes` | `GameCreated` | 参加コード（`join_code`）。`GameOverview` から分けた表 | 進行役と、参加の問い合わせ（参加コードの照合）だけ。**観察者には出さず、DB の権限でも読ませない**（BR-17。観察者が参加コードを知ると参加者として加われるため） |
| `GameSettingsView` | `GameCreated` | 需要系列、初期条件、費用、遅延、公開範囲 | 進行役。参加者・観察者には、需要系列の将来分を出さない（開示の判定、下記） |
| `Lobby` | `ParticipantJoined`、`RoleAssigned`、`RoleUnassigned`、`ObserverInvited`、`ObserverInvitationRevoked`、`ObserverJoined` | 参加者の一覧（役割、共同担当）、観察用の招待の一覧。表示名は周辺ストアから結合する。**資格の失効・再発行・復帰（`CredentialRevoked` など）は購読しない**（資格の状態の正本は周辺ストアの `credentials`。ロビーに資格の状態は出さない。L5） | 進行役。参加者には自分の役割と同じ役割の参加者 |
| `SessionOverview` | `SessionStarted`、`SessionPaused`、`SessionResumed`、`SessionEnded`、`DecisionSaved`、`ProxyDecisionSubmitted`、`WeekCommitted` | 状態、現在週、開始・終了時刻、**入力済みの役割数 `submitted_role_count`（0〜4。値は含めない）**（M3）。確定で 0 に戻る | ゲームの参加者・進行役・観察者 |
| `RoleCurrentState` | `SessionStarted`、`WeekCommitted` | 役割ごとの現在の在庫、受注残、待ち行列、累積費用、**当週に処理する入荷と当週の受注（小売店は当週の需要）**（M2）。小売店は、需要系列でなくこの行から当週の需要を読む | 当該役割の参加者と進行役。他役割へは出さない（FR-04） |
| `CurrentDecisions` | `DecisionSaved`、`ProxyDecisionSubmitted`、`WeekCommitted` | 当週の役割ごとの意思決定（値、版、最後の保存者）。確定でクリア | 当該役割の参加者（自分の値）、進行役（入力状況） |
| `WeekRoleResults`（振り返り） | `WeekCommitted` | 週 × 役割の結果（需要、出荷、発注、在庫、受注残、費用、累積費用）。**終了後に全役割**を開示する | 終了後は全員。プレイ中は自分の役割の行だけ |
| `WeekTeamTotals`（観察） | `WeekCommitted` | 週ごとのチーム合計（発注、在庫、受注残）と寄与者数。**役割別の値を持たない** | 観察者・進行役。公開範囲と寄与者数で抑止（下記） |
| `RetentionPolicyView` | `GameCreated` | 保持日数、保持開始、削除期限（削除の検出に使う） | 運営（システム）。進行役に状況を示す |

**出力（`ExportPackage`）は投影にしません。** 問い合わせの時に、全域の純粋関数 `buildExport(settings, weekRoleResults): ExportPackage`（`Either` を返さない）で、`WeekRoleResults` と設定から作ります。`checksum` と `schema_version` も要求時に算出します。設定と全週記録の CSV・JSON で、設定の種別（カスタムの識別）を含みます。閲覧できるのは進行役です。出力は読み取りの導出であり、最終週の確定（`WeekCommitted` と `SessionEnded` の追記）は出力の作成に依存しません（設計判断 D11）。

**開示の判定（`Disclosure`）** は、投影の読み取りに掛ける純粋関数です。**B1 の実装は `application` に置きます**（読み取りの型 `ProjectedGame` が `application` にあり、`Ports` に依存しない純粋関数。`domain` へ移すのは機械的にできる。変更 #29）。観察者の規則（公開範囲、寄与者数での抑止）は、B9 で `Disclosure.forObservation`（`Observation.kt`）に実装した。観察者が読める行は、専用のポート `ObservationReader`（3 表だけを読む）が返し、公開範囲（`game_settings`。観察者のロールは読めない）と版は、主の読み取りから、行より先に読む。観察を開けるのは観察者と進行役だけ（参加者・無資格は、資格の失敗と同じ 403）。

| ルール | 内容 | 根拠 |
| :--- | :--- | :--- |
| 観察の合計 | 公開範囲が「チーム合計」のときだけ、`WeekTeamTotals` の確定済みの週を出す。寄与者が 2 未満の週は合計を抑止し、理由を示す | BR-17、AC4.1.1、AC4.1.3 |
| 役割別の値 | 役割別の週結果は、終了後だけ全員へ開示する。プレイ中は、自分の役割の行だけ | FR-04、FR-13 |
| 将来の需要 | 需要系列は、プレイ中は小売店にだけ当週分を示し、将来分は取得できない | BR-11 |

観察用の `WeekTeamTotals` は、確定の時点で役割別の値と別の行にしておきます。観察者向けの問い合わせが、役割別の行に**到達できない**ようにするためです（最小権限。[データモデル](./data-model.md)）。**観察者が読める投影は、`GameOverview`（参加コードなし）・`SessionOverview`・`WeekTeamTotals` の 3 表だけ**です（M1。`GameJoinCodes` は読めません）。`SessionOverview` の `submitted_role_count` は、観察画面の「完了状況」（AC4.1.1）に使います。どの役割が入力済みかまで見せるかは、BR-17 との兼ね合いで未決事項です。

## 体験シミュレーション（追加の設計。提案）

『学習する組織』第 3 章の物語を、小売業者・卸売業者・ビール工場の立場で体験する機能のドメインの設計です（要件: [要件定義](../../requirements/beer-game-ts/requirements_definition.md) の FR-19〜FR-23、BR-18〜BR-23。ストーリー: [US7.1〜US7.5](../../requirements/beer-game-ts/user_story.md)。画面: [UI 設計](./ui-design.md) の「体験シミュレーションの画面」）。**本節は設計の提案です。B17（一人で体験。2026-12-06）と B18（みんなで体験。2026-12-07）、B19（観戦。2026-12-07）、B20（体験の振り返り。2026-12-07）、B21（手がかりと判断メモ。2026-12-07）で一部を実装しました（下の「B17 での実装」〜「B21 での実装」）。それ以外は未実装です。** 用語は実装時に `@Term` を付け、生成の用語集へ載せます。

### B17 での実装（提案との違い）

| 項目 | 提案 | 実装（B17） | 理由 |
| :--- | :--- | :--- | :--- |
| 役割の担い手 | `Seat`（`Humans` / `Auto`）で `assignments` を置き換える | **`assignments: RoleMap<Set<ParticipantId>>` は変えず、`GameData`・`SessionData` に `autoRoles: Map<Role, AutoPlayerPolicy>` を足す**（自動の役割の担当者は空集合） | 追加だけで済み、体験でないゲームのイベントと振る舞いが変わらない（[B17 計画](../../development/beer-game-kotlin/bolt_17_plan.md) の判断項目 1） |
| 方針の計算 | `autoOrder(policy, RoleView)` | `AutoPlayerPolicy.orderFor(RoleState)`。`RestoreInventory(target, adjustPercent)` の既定は目標 12・50%・四捨五入、0〜1000 に丸める | 週初の状態（`RoleState`）がそのまま「役割の見え方」に当たり、新しい型が要らなかった |
| 立場 | `Perspective`（`*_STORY`） | ドメインは `Role` のまま。立場（`RETAILER`・`WHOLESALER`・`FACTORY`）の制限は、契約の `Perspective` と `GameError.RoleNotPlayableInScenario` で表す | 立場と役割の対応が固定（D12 案 A）で、別の型にする利点が無かった |
| 自動の発注 | 確定のときに計算 | 提案どおり。`completeDecisions()` で自動の役割を埋める。週ごとのイベントは出さない。`WeekCommitted.decisionSources` は**未実装**（B20 で検討） | — |
| シナリオの ID | `GameCreated.settings` に持つ | 提案どおり（`GameSettings.scenario`）。**投影は ID を持たず、`SCENARIO` から導く**（[データモデル](./data-model.md) の V009） | シナリオが 1 つだけの間は、列を足す利点が無い |
| 資格 | — | 体験者に参加者のブラウザセッションと復帰資格、進行役に**復帰資格だけ**（応答の本文で一度だけ）。進行役の操作は、復帰で得たセッションで行う | 一人の体験の画面は参加者として動く（判断項目 7） |

### B18 での実装（提案との違い）

| 項目 | 提案 | 実装（B18） | 理由 |
| :--- | :--- | :--- | :--- |
| 部屋の作成 | `POST /experiences` で一人・みんなを作る | 提案どおり（`mode: TOGETHER`）。`GameCommand.CreateExperienceRoom` が `GameCreated`（設定に `autoPolicy`）・一次卸の `AutoPlayerAssigned`・観戦用の `ObserverInvited` を 1 回で出す。作成者は進行役 | 観戦の招待（B9）と自動の割り当て（B17）の既存のイベントで足りた |
| 立場の選択 | — | 参加者本人の `GameCommand.ChooseRole`（`PUT /games/{id}/my-role`）。一次卸は選べない（`ensurePlayable`）。体験でないゲームの割り当ては、従来どおり進行役 | 体験では進行役を待たずに選べるようにする（AC7.2.1）。付け替えの規則は D9 と共有（`reassignEvents`） |
| 開始時の自動 | `Seat` を `Auto` に | `StartGame` で、人のいない立場ごとに `AutoPlayerAssigned` を足してから `GameStarted`。人の立場が 1 つも無ければ `game.no_human_role_in_experience` | 開始の判定（4 役割がそろう）を変えずに済む |
| 途中の切り替え | 提案-S1 `RoleSwitchedToAuto` | EV-S11 として実装。**ペイロードに切り替え後の `autoRoles` の全体を持つ**。最後の人の立場は切り替えない（`session.last_human_role`）。切り替えた立場への保存は `session.role_is_auto` | 投影は他の行を読まない純粋関数なので、`auto_roles` を 1 件のイベントから書けるようにした。全員が自動になると誰も進められない |
| 待っている立場 | `GET /experience` で返す | **`GET /sessions/{id}/state`（参加者）の `waitingRoles`**。`GET /experience` は手がかり（B21）と一緒に作る | 待っている立場は、週の入力の状況と同じ読み取りに属する |
| 一人で体験の `autoPolicy` | 一人の体験も記録する | **記録しない（`null`）** | 一人の体験は開始時に方針を使い切り、記録する読み手がいない。既存のイベントの形を変えないため |

### B19 での実装（提案との違い）

| 項目 | 提案 | 実装（B19） | 理由 |
| :--- | :--- | :--- | :--- |
| 公開範囲の検証 | `ValidationError.DisclosureRequiresScenario` | **型で表した。** みんなで体験の部屋の作成は `ExperienceDisclosure`（`TEAM_TOTAL` / `ALL_ROLES_LIVE`）だけを受け、カスタム条件は `ALL_ROLES_LIVE` を含まない一覧で検証する（既存の `DisclosureUnknown`）。新しいエラーは足していない | 選べる場所が部屋の作成だけなので、作れない組み合わせを値として持たせない方が単純 |
| 開始後の変更（AC7.4.5） | 変えられない | 変える操作を作っていない。公開範囲は `GameCreated` の設定だけが決める | 操作が無ければ規則も要らない |
| 観戦の盤面 | `GET /games/{id}/spectate` | **既存の `GET /games/{id}/observation` を広げた。** `ALL_ROLES_LIVE` のときだけ `roles`（在庫・受注残・直近の注文・自動か）、`history`（確定した週・立場ごとの自分の注文）、`submittedRoles`（入力済みの人の立場の名前）を足す | 権限（観察者と進行役）・版・定期的な取得を観察と共有できる。新しい操作・投影・スキーマの変更は要らなかった |
| 需要を見せない（AC7.4.4） | 需要系列を返さない | 役割別の値に**受けた注文を含めない**（小売業者の受けた注文は需要そのもののため）。開示の関数が受けた注文に依存しないことを性質テストで固定した | 過去の週でも需要が分かってしまう |
| 読み取りの元 | 役割別の週結果の読み取りモデル | ゲームの読み取りモデル（`ProjectedGame`）の週結果と役割の状態から、開示の純粋関数（`Disclosure.forObservation`）が組み立てる。観察者用の接続（3 表に限った権限）は変えていない | 権限（GRANT）の変更を避けた |

### B20 での実装（提案との違い）

| 項目 | 提案 | 実装（B20） | 理由 |
| :--- | :--- | :--- | :--- |
| 振り返りの経路 | `GET /games/{id}/experience/review` | **既存の `GET /games/{id}/review` を広げた。** 体験シナリオのゲームのときだけ、任意の `experience`（`scenario`・`demand`・`amplification`・`bookReferences`）を足す | 認可（進行役・参加者・観察者）と終了前の 409（`game.not_ended`）を既存のまま使える。新しい操作は要らなかった |
| 需要の開示 | 設定の需要系列 | 小売業者の受けた注文（週結果）から取る | 1 か所から導く。設定と結果の食い違いが起きない |
| 増幅の倍率 | （未定） | 役割ごとの注文の最大値 ÷ 需要の最大値。小数第 1 位で四捨五入。需要の最大値が 0 なら `null`。4 役割（一次卸（自動）を含む） | アプリケーションの純粋関数 `experienceReviewOf`。需要を定数倍しても倍率が変わらないことを性質テストで固定 |
| 書籍の参考値 | `BookReference(perspective, week, value, unitNote)` | `BookReference(role, week, inventory)`。ドメインの定数（`ExperienceScenario.bookReferences`）。単位の注記は画面の文言 | 立場は D12 で役割に対応づけ済み。注記は表示の関心で、値と一緒に持つ必要が無い |
| 判断メモ・問い | 振り返りの応答に含める | 判断メモは B21。問いは画面の定数 | 判断メモは保存の仕組みの判断を伴う。問いは変わらない文言で、API で返す必要が無い |

### B21 での実装（提案との違い）

| 項目 | 提案 | 実装（B21） | 理由 |
| :--- | :--- | :--- | :--- |
| 手がかりの形 | `StoryCue(perspective, week, messageKey)` | `StoryCue(id: StoryCueId, role, week)`。対象は AC にある 2 件（小売業者の第 4 週 `RETAILER_WEEK_4`、二次卸の第 6 週 `WHOLESALER_WEEK_6`）。**文の正本は画面の定数**（`storyCues.ts`。数字を含まないことを単体テストで固定）で、API は識別子だけを運ぶ | 立場は D12 で役割に対応づけ済み。文は表示の関心で、数量を運ばない形にすると需要が漏れない |
| 手がかりの経路 | `GET /games/{id}/experience` | **既存の `GET /sessions/{id}/state`（参加者）に任意の `storyCue {id}` を足した。** 自分の立場の当週・進行中・手がかりを切っていないときだけ | 待っている立場（B18）と同じ読み取りに属する。新しい操作は要らなかった |
| 手がかりの有無 | `settings.experience` | `GameSettings.storyCues`（既定 true）。イベントの DTO は `false` のときだけ書く（既存のゴールデンを変えない）。投影は `game_overview.story_cues`（V010） | 既存のイベントの形を変えずに足せる |
| 判断メモの保存 | 周辺ストア | `PUT /sessions/{id}/decisions` の任意の `note`。発注の追記と**同じトランザクション**で `decision_notes` に置き換えで書く（`PeripheralWrite.SaveDecisionNote`）。省略はメモを変えず、空はメモを消す。体験でないゲームは 422（項目 `note`。`ValidationError.DecisionNoteNotAllowed`。判定はゲームのストリームの設定から） | D7 のとおりイベントに入れない。発注とメモが食い違わない |
| 判断メモの読み出し | 振り返りの応答 | `ExperienceReview.notes`（役割・週・本文。週の順、同じ週は小売店から工場の順。記入者は出さない）。終了前は誰にも返さない（本人を含む） | 振り返りの認可と 409 を既存のまま使える |
| 保持期限後の削除 | 削除の対象に加える | `game_roots` の外部キー（`ON DELETE CASCADE`）で連鎖して消える。保持の契約テストの表の一覧に足した | 削除の網羅の仕組み（ADR-007）をそのまま使える |

**方針: 中核（`simulateWeek` と 4 役割の `RoleMap`）を変えない。** 体験は、既存の Game・Session 集約の上に、(1) シナリオという設定の種別、(2) 人のいない役割を埋める自動プレイヤー、(3) 読み取り側の物語の付加情報（手がかり、書籍の参考値）を足して実現します。3 段のチェーンにしない理由は D12 を参照してください。

### 用語（体験）

| 用語 | コード上の名称（案） | 定義 |
| :--- | :--- | :--- |
| 体験シナリオ | `ScenarioId`（`LOVERS_BEER`）、`ExperienceScenario` | 物語の条件の組。需要系列（第 1 週 4、第 2 週以降 8）、初期条件（キット準拠: 在庫 12、各段 4）、最終週 24、立場の対応、手がかり、書籍の参考値を持つ定数。`GameSettings` の作成元になる |
| 立場 | `Perspective`（`RETAILER_STORY`、`WHOLESALER_STORY`、`BREWERY_STORY`） | 物語の登場人物の視点。`Role` への対応は固定（小売業者→`RETAILER`、卸売業者→`WHOLESALER`、ビール工場→`FACTORY`）。`DISTRIBUTOR` に対応する立場は無い（BR-18） |
| 席 | `Seat`（`Humans(Set<ParticipantId>)` / `Auto(AutoPlayerPolicy)`）。**B17 では `autoRoles` で実装**（上の表） | 役割の担い手。人（共同担当を含む）か、自動プレイヤーか。体験でないゲームは、常に `Humans`（1 人以上） |
| 自動プレイヤーの方針 | `AutoPlayerPolicy`（`PassThrough`、`RestoreInventory(target, adjustRate)`） | 自動の役割の発注を決める規則（BR-19）。純粋関数 `autoOrder(policy, view)` で計算する |
| 役割の見え方 | `RoleView` | 自動プレイヤーが使ってよい情報。その役割の画面に出るもの（週初の在庫・受注残、当週の入荷・受注）だけ。将来の需要と他の役割の値を含まない |
| 物語の手がかり | `StoryCue(perspective, week, messageKey)` | 立場と週ごとの、数量を含まない出来事の文。シナリオの定数で、イベントに入れない（BR-21） |
| 判断メモ | `DecisionNote` | 体験者が発注に付ける任意の文（140 文字以内）。**個人の記述を含みうるため、イベントに入れず周辺ストアに置く**（D7 と同じ扱い） |
| 書籍の参考値 | `BookReference(role, week, inventory)`（B20 で実装。提案は `perspective`・`value`・`unitNote`） | 書籍の図 3-1〜3-8 から読み取った在庫の値（マイナスは受注残）。振り返りで並べるだけで、計算に使わない |
| 観戦の公開範囲 | `DisclosurePolicy.ALL_ROLES_LIVE` | 公開範囲の新しい値。体験シナリオのゲームでだけ選べ、観察者（観戦者）にプレイ中の役割別の値を見せる（BR-23） |

### 値と規則

```kotlin
enum class ScenarioId { LOVERS_BEER }

/** 設定の種別に、シナリオを加える（BR-14 の Kit / Custom と区別する） */
sealed interface SettingsKind {
    data object Kit : SettingsKind
    data class Custom(val changes: Set<SettingsField>) : SettingsKind
    data class Scenario(val id: ScenarioId) : SettingsKind          // 追加
}

sealed interface Seat {
    data class Humans(val participants: Set<ParticipantId>) : Seat
    data class Auto(val policy: AutoPlayerPolicy) : Seat
}

sealed interface AutoPlayerPolicy {
    /** 受注と同じ数を発注する。一次卸の既定（中継） */
    data object PassThrough : AutoPlayerPolicy
    /** 受注 + 調整率 ×（目標在庫 − 在庫 + 受注残）。発注済みで未着の分は考えない（物語に近い増幅が起きる） */
    data class RestoreInventory(val target: Units, val adjustRate: Ratio) : AutoPlayerPolicy
}

/** 純粋・全域。結果は Quantity の範囲（0〜上限）に丸める */
fun autoOrder(policy: AutoPlayerPolicy, view: RoleView): Quantity = TODO()
```

- **決定性**: `autoOrder` は `RoleView` と方針だけで決まる。同じシナリオ・方針・人の入力の系列からは、同じ結果を再現する（NFR-01、AC7.1.5）。`RestoreInventory` の既定は目標在庫 12、調整率 0.5（丸めは四捨五入）。値は実装の Bolt で golden を書いて確定する。
- **自動の発注は、確定のときに計算する。** 自動プレイヤーは週ごとのイベントを出さず、`decide` が `CommitWeek`（自動確定を含む）の中で、`Auto` の役割の `RoleView` から発注を計算し、人の意思決定と合わせて `simulateWeek` に渡す。自動の発注は確定まで外から見えないため、事前に保存しても利用者に得るものがないから（そのぶん、追記と投影が減る）。
- **確定の条件（BR-22）**: 体験のゲームでは「4 役割がそろう」を「`Humans` の役割の意思決定がそろう」と読み替える。体験でないゲームは、全役割が `Humans` なので、従来の条件と同じになる。
- **自動確定は常に有効**: シナリオのゲームは `CommitMode.AUTO` で作り、`SetCommitMode(MANUAL)` を拒否する（`DomainError.ScenarioRequiresAutoCommit`）。
- **立場の切り替え**: 作成者は、`Humans` の役割を `Auto` に切り替えられる（AC7.2.6）。逆（自動から人へ）は、当面扱わない（未決事項）。
- **公開範囲の検証**: `ALL_ROLES_LIVE` は `SettingsKind.Scenario` のときだけ有効（`ValidationError.DisclosureRequiresScenario`）。開始後は変えられない（AC7.4.5）。**B19 では型（`ExperienceDisclosure`）で表した**（上の「B19 での実装」）。

### 集約への影響

| 集約・関数 | 変更 |
| :--- | :--- |
| Game 集約 | `CreateExperience`（シナリオ、遊び方、立場、自動の方針、手がかりの有無、公開範囲）を受ける。一人で体験するときは、作成・参加・割り当て・開始を**1 つのコマンドの結果**として、`GameCreated`・`ParticipantJoined`・`RoleAssigned`・`AutoPlayerAssigned`・`GameStarted` を同じ追記で返す。`StartGame` の不変条件「各役割に 1 人以上」は、「各役割が `Humans`（1 人以上）か `Auto`、かつ `Humans` の役割が 1 つ以上」に広げる。`DISTRIBUTOR` は常に `Auto(PassThrough)` で、人を割り当てない（`DomainError.RoleNotPlayableInScenario`） |
| Session 集約 | `SessionStarted` の `assignments` を `RoleMap<Seat>` の写しにする（体験でないゲームは全役割 `Humans`）。`SwitchRoleToAuto` で `RoleSwitchedToAuto` を追記し、以後の週の確定で自動の発注を使う |
| `simulateWeek` | **変更しない。** 受け取る意思決定（`RoleMap<Quantity>`）の作り方だけが変わる |
| `WeekCommitted` | `decisionSources`（`RoleMap<DecisionSource>`。`HUMAN` / `PROXY` / `AUTO`）を足し、どの発注が自動だったかを事実として残す（振り返りと出力で示す） |
| 読み取り側 | 物語の手がかり・書籍の参考値は、シナリオの定数から、問い合わせ時に純粋関数で付ける（D11 と同じ考え方）。観戦は、既存の役割別の週結果の読み取りモデルを、`ALL_ROLES_LIVE` の観察者にだけ開く（新しい投影は作らない） |
| 周辺ストア | 判断メモ（`decision_notes`: ゲーム、役割、週、記入者、本文、記入時刻）を足す。保持期限後の削除の対象に加える（AC7.3.5）。**スキーマの変更は確認必須**（[データモデル](./data-model.md) へは承認後に反映する） |

### イベント（提案）

既存の表（EV-G*・EV-S*）には、実装時に移します。番号は実装時に、その時点の最後の番号の次を取ります。

| 仮 ID | イベント | 発生条件（コマンド） | ペイロード |
| :--- | :--- | :--- | :--- |
| 提案-G1（B17 で EV-G13 として実装） | `AutoPlayerAssigned` | `CreateExperience`、または みんなで体験の `StartGame`（人のいない役割ごと） | `role`、`policy` |
| 提案-S1（B18 で EV-S11 として実装） | `RoleSwitchedToAuto` | `SwitchRoleToAuto`。作成者、進行中または一時停止中、`Humans` の役割 | `role`、`policy`、`fromWeek` |
| （変更）EV-G01 | `GameCreated` | `CreateExperience` でも出す | `settings.kind` に `Scenario(id)`、`settings.experience`（手がかりの有無、公開範囲）。**B21 の実装: 手がかりの有無は `settings.storyCues`（切ったときだけ書く）** |
| （変更）EV-S08 | `WeekCommitted` | 体験では、`Humans` の役割がそろったとき | `decisionSources` を追加 |

### API（提案。共有の契約 `apps/beer-game-contracts` へは承認後に反映）

| メソッドとパス | 用途 | 対応 |
| :--- | :--- | :--- |
| `POST /api/v1/experiences` | 体験を作る（一人で・みんなで）。一人なら開始済みで返す | US7.1、US7.2 |
| `GET /api/v1/games/{id}/experience` | シナリオの説明、自分の立場、今週の手がかり（自分の立場の分だけ）。**作らなかった。** 待っている立場は B18 で、今週の手がかりは B21 で、`GET /sessions/{id}/state` の `waitingRoles`・`storyCue` に実装した | US7.3 |
| `PUT /api/v1/games/{id}/my-role`（B18 で追加） | 参加者が自分の立場を選ぶ（`chooseRole`） | US7.2 |
| `PUT /api/v1/sessions/{sessionId}/decisions`（既存） | 既存の保存の本文に、任意の `note`（判断メモ）を足す。**B21 で実装した** | US7.3 |
| `POST /api/v1/sessions/{sessionId}/roles/{role}/auto` | 役割を自動に切り替える（作成者） | US7.2 |
| `GET /api/v1/games/{gameId}/observation`（既存を B19 で広げた） | 観戦の盤面。公開範囲が `ALL_ROLES_LIVE` のときだけ役割別の値・推移・入力済みの立場を足す。それ以外はチーム合計（従来どおり）。別の `GET /games/{id}/spectate` は作らなかった | US7.4 |
| `GET /api/v1/games/{gameId}/review`（既存を B20 で広げた） | 体験シナリオのゲームのときだけ、需要の開示、増幅の倍率、書籍の参考値、**判断メモ（`notes`。B21）**を `experience` に足す（終了後だけ）。問いは画面の定数。別の `GET /games/{id}/experience/review` は作らなかった | US7.5 |

更新は、共有の画面の既存の観察・プレイと同じく、定期的な取得と版の比較で行います（新しい通知の仕組みは足しません）。観戦の画面も同じ方式です。

### テストの観点（実装の Bolt で書く）

- 性質: 同じシナリオ・方針・人の入力 → 同じ全週の状態と費用（`autoOrder` を含む再生の一致）。
- 例: 一人で小売業者、ほかは `RestoreInventory`、人が毎週「受注と同じ数」を発注 → 上流ほど注文の最大値が大きい（増幅が起きる）ことを golden で固定する。
- 例: `PassThrough` だけのチェーン → 注文の最大値は需要の最大値（8）を超えない。
- 権限: 参加者は観戦の盤面と他の役割の値を取得できない。`ALL_ROLES_LIVE` でも需要系列は返らない。
- 手がかり: 他の立場の参加者・観察者・進行役の状態（`GET /sessions/{id}/state`）に、手がかりが含まれない（B21 の受け入れ AC7.3.2 で確かめる）。

## 設計判断

### D1: ストリームの単位は、1 ゲームにつき `game` と `session` の 2 本

| 案 | 内容 | 評価 |
| :--- | :--- | :--- |
| **A（採用）** | `game`（準備）と `session`（進行）の 2 本 | beer-game2 の ADR-004 と同じ整合性の範囲。進行中の追記が準備のストリームと競合しない。1 ストリームは最大でも数百〜千件程度（見積もり: 50 週 ×（4 役割 × 数回の保存 + 確定）） |
| B | 1 ゲームにつき 1 本 | 開始が単純になる。進行中の追記が、資格の失効や復帰と同じ版を取り合い、競合の再試行が増える |
| C | 役割ごとのストリーム | 週確定（4 役割が揃って一度だけ）が複数のストリームにまたがり、分散した整合性が必要になる |

トレードオフ: A は、`StartGame` だけが 2 ストリームをまたぐ例外になります（D3）。C は整合性の範囲に合いません。

### D2: ゲームの「終了」は `game` ストリームに書かず、投影で導出する

| 案 | 内容 | 評価 |
| :--- | :--- | :--- |
| **A（採用）** | `SessionEnded` を終了の事実とし、`GameOverview.status` が導出する | ストリームをまたがない。`game` 側の規則（終了後の割り当て拒否など）は、`Started` で既に拒否される |
| B | `SessionEnded` の購読者が `GameEnded` を `game` へ追記する | 結果整合になり、終了直後の短い間、2 つのストリームが食い違う |
| C | 最終週の確定で 2 ストリームへ同時に追記する | 進行中の追記が `game` の版を取り合い、資格の失効や復帰と競合する |

トレードオフ: A は、「ゲームが終了したか」を `game` ストリームだけから知れません。この判定は、読み取り側（投影）だけが必要とします。終了後の資格の扱い（NF-S4）は、`Started` の規則で足りるかを未決事項で確認します。

### D3: `StartGame` は 2 ストリームへの原子的な追記

`game` に `GameStarted`、`session` に `SessionStarted` を同一トランザクションで追記します（ガイド §7.6 の複数ストリームのコマンド）。両ストリームの期待する版を渡し、競合を検出します。

| 案 | 内容 | 評価 |
| :--- | :--- | :--- |
| **A（採用）** | 1 トランザクションで 2 ストリームへ追記 | 開始の一回性を保つ。beer-game2 の「例外的な同一トランザクション」と同じ |
| B | `GameStarted` の購読者が `SessionStarted` を追記（プロセスマネージャー） | 結果整合。`GameStarted` と `SessionStarted` の間に、開始済みだが進行できない状態が生まれ、障害時の回復手順が要る |

### D4: `SessionStarted` が設定と役割の割り当ての写しを運ぶ

`session` の `decide` は、`game` ストリームを読みません。操作者の役割の確認を、`SessionStarted` の写しだけで行います。

| 案 | 内容 | 評価 |
| :--- | :--- | :--- |
| **A（採用）** | 写しを運ぶ | `session` が自己完結し、読み込みが 1 ストリームで済む。開始後は設定も割り当ても変わらないので、写しは古くならない |
| B | 毎回 `game` を読んで確認 | beer-game2 の ADR-004 が懸念した「毎回の読み取り」が残る。ストリームの版の取り合いは起きないが、読み込みと整合の確認が増える |

トレードオフ: 開始後に、参加者の入れ替えや共同担当の追加をしたくなった場合は、写しを更新するイベントが要ります。**入れ替えは B5（Step 3.5）で、`RoleHolderReplaced`（EV-S09）として足す設計にした**（提案。ゲート 3.5 で人が確認する）。共同担当の**追加**は未決事項のままです。

### D5: `WeekCommitted` は結果と次週の状態を事実として含む

| 案 | 内容 | 評価 |
| :--- | :--- | :--- |
| **A（採用）** | イベントに `results` と `nextStates` を含め、`evolve` は採用するだけ | 後で計算規則を直しても、過去のゲームの再生結果が変わらない。投影は再計算せずに行を作れる。復元（FR-12）は再生だけで一致する |
| B | イベントには入力（意思決定）だけを持たせ、`evolve` が `simulateWeek` で再計算 | イベントが小さい。規則の変更が過去のゲームを書き換える。再生のたびに計算する |

トレードオフ: A はイベントが大きい（1 週で 4 役割分の結果と待ち行列）。1 ゲームの総量は小さい（[データモデル](./data-model.md)）。

検証（M18）: `evolve` が `simulateWeek` を呼ばないことは、`simulateWeek` が出すはずの値と**意図的に違う `nextStates`** を持つ `WeekCommitted` を Given にして、状態がその値をそのまま採用することで確かめます（呼び直していれば、違う値になって失敗する）。ドメインの純粋性（時計・乱数を読まない）は、静的検査（detekt の `ForbiddenMethodCall`）で守ります（[テスト戦略](./test-strategy.md)）。

### D6: 自動確定は `decide` が複数イベントを返すことで表す

前述の `SaveDecision` の `decide` を参照してください。代替案は、保存の後に購読者が確定コマンドを発行する案（結果整合で、保存と確定の間に別の人が変更できる）と、確定に猶予を設ける案（確定が遅れ、実装が複雑になる）です。ADR-008 の判断を引き継ぎます。

### D7: 個人情報と秘密は、イベントに入れず周辺ストアに置く

表示名は個人情報（NFR-07）、資格のダイジェストは秘密です。NF-S14 は「監査、ログ、テレメトリ、出力に、表示名と資格を含めない」ことを求め、**イベントは監査の記録**です。

| 案 | 内容 | 評価 |
| :--- | :--- | :--- |
| **A（採用）** | イベントは ID と有効期限だけ。表示名は `display_profiles`、資格のダイジェストは `credentials` に、同じトランザクションで書く | イベントを監査として公開・出力しても漏れない。再生では表示名が復元されないが、業務の状態には不要 |
| B | イベントに暗号化して含め、鍵の破棄で消す（crypto-shredding） | 再生で復元できる。鍵管理が増え、保持削除は元々行単位で足りる |
| C | イベントに平文で含める | NF-S14 に反する |

### D8: RetentionSaga は ES にせず、プロセスマネージャーの状態を持つ

保持削除の記録は、ゲームのデータが消えた後も残す必要があります（証跡）。

| 案 | 内容 | 評価 |
| :--- | :--- | :--- |
| A | `events` に `retention` ストリームを追加 | `events` は `game_roots` への外部キーで連鎖削除されるため、削除の記録が一緒に消える。例外が要る |
| B | 削除の記録専用のイベント表を別に作る | 一貫するが、表が 1 つ増え、再生する利点（履歴はごく小さい）が無い |
| **C（採用）** | 状態の行（`deletion_runs`、`deletion_attempts`、`deletion_receipts`）。遷移の規則は純粋な `decide` / `evolve` | 単純。試行の履歴は `deletion_attempts` が持つ |

トレードオフ: 「状態はイベントの列」の例外です。ゲームの業務の事実ではなく、運用の手続きの状態であることが理由です。

### D9: 共同担当の割り当ての付け替え

`AssignRole` は、すでに別の役割にいる参加者に対して `RoleUnassigned` と `RoleAssigned` の 2 イベントを返します（[ガイド §7.4](../../reference/関数型プログラミングガイド_Kotlin編.md) の 1 コマンドから複数イベント）。同じ役割への再割り当ては、イベントを返さず（`Right(emptyList())`）、履歴に足しません。**D9 は準備中の規則で、B5 の開始後の入れ替え（「役割の入れ替え」）は変えません。** 開始後は、別の役割にいる人の付け替えを従来どおり `NotPreparing` で拒否し、同じ役割への割り当て直しは履歴に足しません。

| 案 | 内容 | 評価 |
| :--- | :--- | :--- |
| **A（採用）** | 付け替えを受け付け、2 イベントで残す。UI は「現在の役割から移します」と明示する | 進行役の操作が 1 回で済む。移動が履歴に残る |
| B | 付け替えを拒否し、先に解除を要求する | 黙って移ることがない。進行役の操作が増える |

**AC1.2.5 の解釈（M4）。** 要件の AC1.2.5 は「割り当てず理由を示す」とあり、字面は `B`（拒否）に近い案です。本書は、AC1.2.5 の趣旨を「**1 人が同時に 2 つの役割を持たない**」ことと解釈し、黙って付け替えるのでなく、UI が移動を明示することで満たすとします。この解釈は、要件側の AC1.2.5 の文言の改訂（「別の役割にいる参加者は、元の役割から移す旨を示して割り当てる」）を依頼する事項として、未決事項に残します。

### D10: `CommitWeek` の前提は、`session` ストリームの版でなく、週と意思決定の版

| 案 | 内容 | 評価 |
| :--- | :--- | :--- |
| **A（採用）** | `CommitWeek(requestedWeek, basis: RoleMap<DecisionVersion>)`。週が違えば `WeekAdvanced`、週が同じで `basis` が現在の版と違えば `DecisionsChanged` | 確定の前提が「確定の根拠にした入力」そのものになる。共同担当の保存でストリームの版が進んでも、入力が変わっていなければ確定できる。画面の文言が事実と合う |
| B | `expectedVersion: StreamVersion`（`StaleVersion`）のまま | 実装が単純。ただし、共同担当が保存し直しただけで `StaleVersion` になり、画面に事実と違う「すでに確定されています」が出る |
| C | `StaleVersion` を「週が進んだ」と「状態が更新された」の 2 つに分ける | 文言は分けられる。ただし、入力が変わっていない更新（確定の根拠に無関係な追記）でも拒否される |

トレードオフ: A は、コマンドが `basis`（4 役割の版）を運びます。API の `If-Match` は `SaveDecision`（意思決定の版）だけに付け、`CommitWeek` は本文に `requestedWeek` と `basis` を持ちます。

### D11: 出力は投影にせず、問い合わせ時に純粋関数で作る

| 案 | 内容 | 評価 |
| :--- | :--- | :--- |
| **A（採用）** | 問い合わせ時に、全域の純粋関数 `buildExport(settings, weekRoleResults): ExportPackage` で作る。`checksum` と `schema_version` も要求時に算出する | 最終週の確定（Must）が出力（Should）の作成に依存しない。途中状態（準備中・失敗）が無く、画面に「準備中」が要らない。表が 1 つ減る |
| B | `SessionEnded` の同期投影として `export_packages` に保存する | 取得が速い。ただし、投影の失敗が最終週の確定の追記を失敗させうる |
| C | `SessionEnded` の後に、別のトランザクションで非同期に作る | 確定とは切り離せる。ただし、「準備中」の状態、失敗時の再試行、画面の待ちが要る |

トレードオフ: A は、要求のたびに計算します。1 ゲームの結果は小さい（50 週 × 4 役割）ため許容し、重ければ将来キャッシュを検討します（未決事項）。

### D12: 体験の 3 つの立場を、4 役割のチェーンに対応させる（2026-12-06 人が案 A を承認）

| 案 | 内容 | 評価 |
| :--- | :--- | :--- |
| **A（採用）** | 4 役割のまま。小売業者＝`RETAILER`、卸売業者＝`WHOLESALER`、ビール工場＝`FACTORY`。`DISTRIBUTOR` は常に自動（中継） | `simulateWeek`、`RoleMap`、スキーマ、3 実装（Kotlin・Rust・TS）の中核を変えない。中継のぶん、卸売業者からビール工場までの遅れが書籍より長くなる（増幅は起きる） |
| B | チェーンの段数を設定にし（`ChainLayout`: 4 段 / 3 段）、`RoleMap` を段数に依存しない形にする | 書籍に忠実。ただし、型（「4 役割が揃う」を型で表す設計）、投影、スキーマ、契約、3 実装の中核に広く影響する |
| C | 3 段専用の別のシミュレーターを作る | 忠実で既存に影響しない。ただし、計算の規則が 2 つになり、同じ不変条件を 2 回保守する |

トレードオフ: A は、書籍の遅れの長さ（発注から入荷まで約 4 週）を小売業者と卸売業者の間では保ち、上流では中継の 4 週ぶん長くなります。体験の学び（遅れと見えなさが増幅を生む）は損なわないと判断し、A で作り、体験の利用者の評価で B を再検討します。**2026-12-06 に人が案 A を承認しました。**

## beer-game2 からの変更

#25 以降は、**B1 の実装（2026-11-14）で、設計書の初稿から変わった点**です（左の列は beer-game2 でなく、この設計書の初稿の記述）。

| # | beer-game2 | beer-game-kotlin | 理由 |
| :--- | :--- | :--- | :--- |
| 1 | 集約は、状態を直接更新し、イベントは監査用に別に残す | 集約は `decide` / `evolve` の純粋関数。状態はイベントの列 | ES（ガイド §7.3〜§7.4） |
| 2 | 集約のメソッド（`assign`、`commitWeek` など）が状態を変更する | `sealed interface` の Command を `decide` が検証し、Event を返す。失敗は `Either<DomainError, …>` | 型で失敗を表す（ガイド §3） |
| 3 | `Game` 集約に `ended` を含む | `game` ストリームは `Preparing` / `Started`。終了は投影が導出（D2） | ストリームをまたがない |
| 4 | 開始は 2 つの集約の同一トランザクション（例外） | `startGame` が 2 ストリームへ原子的に追記（D3）。`SessionStarted` が設定と割り当ての写しを運ぶ（D4） | 版つきの追記で一回性を保つ |
| 5 | 操作者の役割を `Game` の割り当てで確認（読み取り） | `SessionStarted` の写しで確認 | `session` を自己完結に |
| 6 | 自動確定は、同一トランザクション内で `Session` が判断 | `decide` が `DecisionSaved` と `WeekCommitted`（と `SessionEnded`）を 1 回の追記で返す | ES での表現（D6） |
| 7 | 週結果は、集約の履歴と、役割別の行（DB） | `WeekCommitted` に含め、`WeekRoleResults` が投影 | CQRS |
| 8 | 値オブジェクトは TypeScript の型 | `value class`、`RoleMap<A>`、スマートコンストラクタ（`Either`） | 不正な値を型で排除 |
| 9 | 設定の検証は、最初の誤りで止まる（想定） | 入力の誤りを `NonEmptyList<ValidationError>` に集める（[ガイド §3.4](../../reference/関数型プログラミングガイド_Kotlin編.md)） | AC1.1.2、AC1.1.4 |
| 10 | 表示名・資格のダイジェストは、集約の表に置く | イベントに入れず、周辺ストアへ（D7） | NF-S14（イベントが監査の記録） |
| 11 | RetentionSaga は集約 | プロセスマネージャー。状態の行で持つ（D8） | 削除後も証跡を残す |
| 12 | 時刻・乱数はユースケースが集約へ渡す | コマンドの `at`、`gameId`、`JoinCode` などの値として運ぶ。`decide` は時計を読まない | 純粋性の維持（ガイド §4.4） |
| 13 | 共同担当の付け替えは暗黙 | `AssignRole` が 2 イベントを返す（D9） | イベントで事実を残す |
| 14 | `WeekCommitted` に役割別の結果と確定の方式 | 同じ内容に、`decisions`、`nextStates` を加える（D5） | 再生で一致し、規則の変更に強い |
| 15 | `ExportPackage` は `SessionEnded` の投影（`PENDING`・`COMPLETE`・`FAILED`） | 投影にせず、問い合わせ時に全域の純粋関数 `buildExport` で作る（D11） | 最終週の確定を出力の作成から切り離す |
| 16 | `CommitWeek` は `expectedVersion`（ストリームの版）で `StaleVersion` | `CommitWeek(requestedWeek, basis)`。`WeekAdvanced` と `DecisionsChanged`。`StaleVersion` は廃止（D10） | 共同担当の保存だけで拒否しない |
| 17 | 代理入力は進行中のみ、`requestedWeek` なし、確定しない | 一時停止中も受け付け、`requestedWeek` を持ち、進行中の `AUTO` で揃えば確定する | UC-09（停止 → 代理入力 → 再開）、AC2.4.1 |
| 18 | `game_overview` に参加コードを含む | 参加コードを `GameJoinCodes`（表 `game_join_codes`）に分ける。観察者は読めない | BR-17（観察者が参加者として加われない） |
| 19 | 役割状態は在庫・受注残・待ち行列・累積費用 | 当週に処理する入荷と当週の受注（小売店は当週の需要）を加え、`simulateWeek` が次週分まで返す | 小売店が需要系列を読まずに当週の需要を得る（BR-11、AC2.1.1） |
| 20 | 観察画面の完了状況は集計で導出 | `SessionOverview` に `submitted_role_count` を持たせる | AC4.1.1 |
| 21 | `evolve` は集約のメソッドの内部（強制キャストの有無は規定なし） | 全域な `when`（else なし、強制キャストなし）。不正な遷移は状態を変えず `InvalidTransition` を検知する | ガイド §9.6、`ClassCastException` でストリームが止まるのを避ける |
| 22 | 投影は `(行, イベント) -> 行`（本書の初稿） | `Event -> List<RowChange>`。他の投影を読まない | 1 件の `WeekCommitted` が複数の表を書く。再構築の順序に依存しない |
| 23 | 保持方針に「方針の版」を持つ | 持たない（方針が単一で版の比較が要らない） | 版を比べる相手がいない |
| 24 | `Lobby` が `CredentialRevoked` を購読（初稿） | 購読しない（資格の状態は `credentials` が正本） | domain と data-model の不一致の解消（L5） |
| 25 | 流れの数量にも `Quantity`（0〜1000）を使う書き方（B1 の設計時） | 上限のない非負の `Units` を足す。`Quantity` は発注・生産要請だけ（2026-11-14、B1） | 在庫・受注残・出荷は 1000 を超えうる（Step 4） |
| 26 | `Pipeline` は長さが遅延に等しく、先頭が次週に到着する。注文・配送・生産の 3 種類 | **長さは「遅延 − 1」**。当週の入荷は `arrivals` に別に持つ。**待ち行列は `orderPipeline` と `deliveryPipeline`（工場では生産）の 2 つ**。`Delay` の値オブジェクトは作らない（2026-11-14、B1） | `arrivals` と `orders` を別に持つため、長さを遅延に等しくすると実効の遅延が 1 週長くなる。beer-game2 の挙動（2 週遅延）と一致させる（Step 4） |
| 27 | `GameSettings` が初期条件・遅延・公開範囲・設定の種別を含む | B1 は**キット準拠の項目だけ**（最終週、需要系列、費用方針、確定方式）。`simulateWeek` は最小の `SimulationSettings` を受ける。`CommitMode` ほか `CommitKind`・`EndReason`・`Editor` は B1 で使う値だけの enum / sealed（B5・B8 で足す）（2026-11-14、B1） | カスタムの設定は B7（Step 5・6） |
| 28 | `replay` は再生側（アダプターの境界）が持つ | `replayGame`・`replaySession` と `InvalidTransition`・`Replayed` は `domain`（2026-11-14、B1） | 純粋関数なので `domain` に置ける（Step 5・6） |
| 29 | `Disclosure` は `domain` | `application` に置く（2026-11-14、B1） | 読み取りの型が `application` にある（Step 8）。移すのは機械的 |
| 30 | `SessionStarted` のペイロードに `gameId` が無い | `gameId` を足す（2026-11-14、B1） | `evolve` が `SessionData.gameId` を作れない。封筒の `gameId` は `evolve` に渡らない（Step 5・6） |
| 31 | `startGame` は `Either<StartError, StartDecision>`。判定順は、準備中でなければ `NotPreparing` が先 | `StartError` を作らず `Either<DomainError, StartDecision>`。判定順は 権限 → 開始済み（`AlreadyStarted`）→ 開始条件。`SessionError` は `NotActive`・`AlreadyEnded` で、`NotStarted` は作らない（2026-11-14、B1） | 型の重複を避ける。権限のない人に開始済みかを知らせない（Step 5・6） |
| 32 | `DomainError` の `code` に一覧が無い | 14 件の一覧と、受付終了後の参加は 409 `game.not_preparing`、参加コードの不明・形式不正は 403 `game.invitation_invalid`（`GameError.InvitationInvalid` を追加）（2026-11-14、B1） | AC1.2.2 は受付終了の理由を示す。`DomainError` は封印されている（Step 8・9） |

| 33 | `SessionState.Paused(data)`、`Editor` は参加者と進行役、停止中の拒否は `NotActive` | `Paused(data, version)`（ほかの状態と同じく版を持つ）。`Editor.ByFacilitator(gameId)`（表示名を含まない）。停止中の保存・確定は新しい `SessionError.Paused`（`session.paused`、ゲート 1 の決定）。`evolveSession` は `SessionEvolve.kt` に分けた（2026-11-15、B5 Step 2） | 停止中を未開始と区別して画面に示す。状態が 4 つになり、1 つの関数では静的解析の複雑さの上限を超える |
| 34 | 保存回数の上限は、`SessionData` に役割ごとの回数を持つ（B5 計画 2.5） | 回数は**意思決定の版と同じ**ため、`SessionData` に項目を足さない。`SaveDecision` と `SubmitProxyDecision` の判定に `hasSaveCapacity(role)` を使う（2026-11-15、B5 Step 2） | 同じ事実を二重に持たない。共同入力（B6）が版の意味を変えるなら、そのとき回数を分ける |
| 35 | `CredentialValidity` は発行時刻・有効期限・失効時刻 | **有効期限と `revoked`（失効したか）だけ**。時刻は封筒の `occurredAt` と `credentials.revoked_at` が持つ（2026-11-15、B5 Step 3） | `evolve` は封筒を読まず、イベントのペイロードに時刻が無い。同じ事実を二重に持たない |
| 36 | 失効していない資格の再発行の扱いは未決 | 拒否する（`GameError.CredentialNotRevoked`、409）。失効・再発行の対象は参加者だけで、進行役自身は `Forbidden`。未作成も `Forbidden`（進行役になれる人がいない）。復帰は、操作者が主体自身であることも検査し、失敗はすべて同じ `Forbidden("復帰できない")`（2026-11-15、B5 Step 3。ゲート 1 の決定の反映） | 漏洩した資格の被害を止める。有効な資格を黙って置き換えない。資格の存在・期限・失効を、復帰の失敗から推測させない（NF-S12） |
| 37 | 開始後の入れ替えのコマンド・規則が無い（「開始後の入れ替え」は未決） | 既存の `AssignRole` を開始後も受け付け、**2 ストリームの関数 `assignRoleAfterStart`** が `ParticipantReplaced`・`CredentialRevoked`・`RoleAssigned`（game）と `RoleHolderReplaced`（session）を同一トランザクションで返す。旧担当者の資格を自動失効し、履歴と入力者のラベルは残す（2026-11-15、B5 Step 3.5.1。**提案。ゲート 3.5 で人が確認する**） | 写し（D4）を更新しないと新担当者が保存できない。コマンドと経路を増やさず、準備中の付け替え（D9）と同じ入口にする（ゲート 1 の決定） |
| 43（B9。2026-11-17。表の並びは追記の順） | 観察用の招待コードは `InvitationCode` の値オブジェクトで、招待を `GameData` が引く | 招待コードの値は、ドメインに持たない（**型を作らない**）。`credentials`（`kind = OBSERVER_INVITATION`）のダイジェストの行で、コードから招待の ID を引く（境界の責務）。コードの形は、資格の鍵の版の接頭辞つきの乱数（参加コードと同じ生成器。値・ダイジェストは別）。有効期間は 7 日（仮置き）。観察者は復帰資格を持たない。観察を開けるのは、観察者と進行役（2026-11-17、B9。**判断項目は未承認**） | 値をイベントに入れない（D7）。参加コードの列挙と同じ扱いで、不明・失効・期限切れを区別しない 403 にする |
| 38 | `assignRoleAfterStart` のスケッチ（セッションの状態は `Active`・`Paused` の確認だけ。`evolve` は入れ替えの事実を採用） | **実装**（2026-11-15、B5 Step 3.5.2〜3.5.4。実装の確認はゲート 3.5 で人が行う）: 関数は `ReplaceDecision.kt`（`ReplaceDecision` と同じファイル）。(1) セッションの確認は `openData()` を使い、**未開始は `NotActive`**、終了後は `AlreadyEnded`（スケッチは終了後と同じ扱い）。(2) 新担当者の資格の確認は `credentials[subject]?.revoked == false`（資格の行がない参加者は `CredentialAlreadyRevoked`。参加時に必ず発行されるので到達しない列）。(3) **`evolveGame` の `RoleAssigned` は、開始後も役割を付ける**（準備中と同じ `updateData`。従来は準備中だけで、開始済みでは状態を変えなかった）。`ParticipantReplaced` は開始後だけ旧担当者の役割を外す（準備中・未作成・未知の参加者は状態を変えない）。(4) `RoleHolderReplaced` は進行中・一時停止中だけ写しを更新する（未開始・終了後は状態を変えない） | 開始後の `RoleAssigned` を採用しないと、入れ替えの結果が再生で復元できない。`decide` が作らない列は、これまでどおり状態を変えずに返す（`replay` が検知する） |
| 39（B5 Step 4.7。2026-11-15） | 投影は `SessionStarted`・`DecisionSaved`・`WeekCommitted` などを購読する（B1） | `SessionPaused`・`SessionResumed`（`session_overview.status` を PAUSED・ACTIVE）、`ProxyDecisionSubmitted`（`current_decisions` に進行役の入力者で書き、`submitted_role_count` を更新）、`ParticipantReplaced`（`lobby_participants` の `role` を NULL、`replaced_at` を書く行の変更。DB の列はマイグレーション（Step 5.5）まで無い）を購読する。**資格のイベント（`CredentialRevoked`・`CredentialReissued`・`ParticipationRecovered`）と `RoleHolderReplaced` は、どの投影も購読しない**（L5。資格の状態の正本は `credentials`、割り当ての写しは session ストリームの再生） | 投影の契約テストで、資格のイベントが行を作らないことを確認 |
| 40（B5 Step 8.4。2026-11-15） | 用語・イベントの一覧は、設計書の手書きの表だけ（ユビキタス言語、ドメインイベントの表） | **コードから生成する一覧を足した**: 型に注釈 `@Term`・`@EventSpec`（`Documentation.kt`。標準ライブラリだけ）を付け、`LivingDocumentationSpec` が [イベント一覧](./generated/events.md)・[用語集](./generated/glossary.md) を生成する。**手書きの EV 表は残し**、生成物との不一致（ID・名前）を試験が検出する（実装済みの 17 イベントの ID と名前が、EV 表と一致）。未実装のイベント（EV-G05〜G07、EV-S07）は、生成物の「設計書にあり、まだ実装が無いイベント」に載る。EV 表を生成物への参照に置き換えるかは、人の判断（[ADR-018](../../adr/beer-game-kotlin/018-living-documentation-annotations.md)、提案） | 開発戦略の「手作業で更新する一覧は作らない」。生成物と手書きの境界: 生成物 = ID・名前・ストリーム・ペイロードの項目・購読する投影・用語、手書き = 意図・判断・却下した代替案 |
| 42（B6 Step 3・6。2026-11-16） | `DecisionEntry` は数量・版・保存者（`Editor`）だけで、応答（409 の `latest`・`current`、状況）に、保存の時刻と表示名を含める方法は未定 | **ドメインは変えない**（`DecisionEntry`・イベントに時刻と表示名を足さない。N-1 に影響なし）。保存の時刻は投影 `current_decisions.updated_at`（イベントの時刻）、表示名は参加者の行の結合（周辺ストアの表示名）から、application の開示の規則（`Disclosure`・`ConflictDisclosure`）が組み立てる。競合の応答の詳細は、失敗の後に投影を 1 回読んで作る | 判断項目 7。`SnapshotSpec`・`CoInputHttpSpec`・`ApplicationFlowContract` |
| 41（B6 Step 2。2026-11-16） | 差の表 34 は「共同入力（B6）が版の意味を変えるなら、そのとき回数を分ける」と条件を残していた | **版の意味は変えない（B6 判断項目 5 の結論）ので、回数を分けない**。共同担当（同じ役割に 2 人以上）でも、意思決定の版は役割・週ごとの保存の通し番号で、`hasSaveCapacity` の上限 9 回は役割ごとに共同担当で共有する（担当者の人数では増えない）。拒否された保存（`DecisionConflict`・`SaveLimitReached`・`WeekAdvanced`）は版も保存回数も進めない。**同じ値の保存し直しも 1 回に数え、版が進むので、古い根拠での確定は `DecisionsChanged`**（版は値の変化でなく保存で数える）。`DecisionEntry`・`DecisionSaved`・`SessionError` は変えない（判断項目 7。保存の時刻はイベントに足さない）。**実装（`Session.kt`）は変更なし**で、共同担当の振る舞いを `SessionCoInputSpec`・`CoInputPropertySpec` が固定する | 判定の実装は B1・B5 から共同担当で正しく働く。足りなかったのは、同じ役割に 2 人いる Given の試験だった |

## 未決事項

- **体験シミュレーション（提案。人が確認する）**: (1) ~~D12 の立場の対応~~ 案 A で承認済み（2026-12-06）。(2) `RestoreInventory` の既定値（目標在庫 12、調整率 0.5）と丸め。(3) 自動から人への切り替え（途中参加）を許すか。(4) 判断メモの周辺ストアのスキーマ（確認必須）と、出力に含める既定。(5) 一人で体験するとき、作成者の資格を進行役と参加者の 2 つにするか、1 つにまとめるか。
- 開始後に、共同担当の参加者を**追加**できるか。できる場合、写しを更新するイベントが要ります（D4）。当面は、準備中だけとします（beer-game2 と同じ）。**入れ替え（担当者を替える）は、B5 で別に扱う**（「役割の入れ替え」）。
- **開始後に新しく参加する人**（`JoinGame` は準備中だけ）。入れ替えの対象は「開始前に参加し、役割を持たなかった参加者」に限られるため、開始後に参加が必要になった担当者の交代は、準備中に予備の参加者を参加させておく運用になる。開始後の参加を認めるかは未決（B5 の範囲外）。
- **入れ替えの未決（B5 Step 3.5。ゲート 3.5 で人が決める）**: (1) 共同担当がいる役割は、担当者全員が外れる設計でよいか（1 人だけを外す案もある）。(2) 終了後の入れ替えを拒否する設計でよいか。(3) `ParticipantReplaced`・`RoleHolderReplaced` の名前と形。(4) ロビーの「入れ替えられた」印の列（スキーマ変更。確認必須。[データモデル](./data-model.md)）。(5) `AssignRole` を 2 ストリームの関数に分ける構造の追加（`assignRoleAfterStart`）。
- 観察用の招待の有効期間の既定値、観察者の人数の上限、参加者数の上限、観察者の復帰の要否（beer-game2 の未決事項を引き継ぎ）。
- 遅延の週数のカスタム範囲（0〜何週まで）と、待ち行列の初期値の決め方。**遅延 0 を許すか（B1 で判明）**: 待ち行列の長さが「遅延 − 1」のため、遅延 0 は長さ −1 になり表せない（beer-game2 も遅延は 1 週以上）。テスト戦略の「遅延 0 を含むカスタムの遅延」の golden は、遅延 0 を許すと決めるまで書けない。遅延 1（待ち行列が空）の golden は書いた。実装は、遅延 0 を許さない前提です。
- **需要の上限（B1 で判明）。** 実装は `DemandSeries` の各週を `Quantity` の範囲（0〜1000）で検証する。設計書に需要の上限の規定は無く、「0 以上の整数」だけだった。実装が正しいかは未決（根拠は `Quantity` の 0〜1000 と需要系列の「0 以上」の組）。
- **単独の `UnassignRole`（判断項目 #13）。** B1 は実装していない（付け替えの内部の `RoleUnassigned` だけ。`evolveGame` は処理できる）。B1 に含めるかは未決。含めない場合は、UI 設計の S04 から「外す」を除く。
- ~~**同じ役割に別の参加者を割り当てる（共同担当）を、B1 で拒否するか。**~~ **解消（B6 Step 2。2026-11-16）**: 準備中の共同担当は拒否しない。AC1.2.4 の受入条件として、`GameDecideSpec`（2 人目・3 人目の割り当て）と `SessionCoInputSpec`（共同担当のどちらも保存できる）で固定した。人数の上限は設けない（B6 判断項目 4）。開始後の追加は、上の未決のとおり範囲外のまま。
- `ParticipantJoined` の重複（同じ参加者の ID が再び来る）。`decideGame` は ID の重複を検査せず、`evolveGame` が不正な遷移として扱う（ID は境界が生成する前提）。重複の `DomainError` が要るかは未決。
- `JoinCode` の検証は 8 桁以上の長さだけ（文字の種類は未決）。`RetentionDays` は 1〜3650。`DisplayName` の長さは Unicode のコードポイント数で数える（1〜80。UI の `maxLength` との一致は未確認）。
- `Forbidden` の理由の文言（日本語）は仮置き。試験は型だけを確かめる。
- 自動確定の猶予（beer-game2 は設けない）。設けるなら `decide` に時間の入力が要ります。
- `SetCommitMode(AUTO)` で、進行中にすでに 4 役割が揃っている場合に、ただちに確定するか（本書は確定する案。一時停止中は確定せず再開時に判定）。ユーザーストーリー AC2.4.x と照合します。
- 代理入力に意思決定の版を要求しない（進行役の最終決定。版は 1 増やす）扱いが、AC3.1.x と整合するか。
- 出力（`buildExport`）が大きい場合のキャッシュの要否（D11。要求時に作るため、当面は不要）。
- キット準拠の既定の需要系列（ASM-01）。JSD の値を確認するまで、`KitPreset` の `demand` は未確定です（B1 は、作成の入力で `finalWeek` と `demand` を必須とし、受け入れは手で選んだ系列を使う。JSD 準拠の受入判定は保留）。
- 数量の上限（既定 1000）を、固定値にするか、`GameSettings` の項目にするか。
- 終了後の資格の扱い（NF-S4）。`Started` の規則で足りるか、終了後は `Ended` の投影で拒否するか。
- **保持の開始の起点（M5。暫定の決定。人の確認が要る）。** 現在の配線どおり**作成時**を起点とします。ロビー・ゲーム作成後・S09 に削除予定日と「バックアップには削除後も最大 7 日残る」を表示し、終了後の振り返りと出力の猶予が短くなりうることも画面で示します。**暫定です。終了済みゲームは終了時から数える案（ユーザー代表の提案）は未決**です（事前に作成した研修の振り返りの取り出し期間が短くなる懸念があるため）。
- AC1.2.5 の文言の改訂（D9、M4）。要件側で「別の役割にいる参加者は、元の役割から移す旨を示して割り当てる」へ改訂するかを、ユーザーストーリーの所有者に確認します（承認ゲート）。
- `SessionOverview.submitted_role_count` に加えて、どの役割が入力済みかまで観察者に見せるか（M3。BR-17 との兼ね合い。当面は件数だけ）。
- 不正な遷移の検知（`InvalidTransition`）の通知先と閾値（M13。ログとメトリクスは決定。アラートにするかは運用で決める）。
- 再構築とコマンドの同時実行制御（M23）。ロック待ちの上限と、再構築中のコマンドの応答（短い待ち、または 503 `app.retry_exhausted`）は [データモデル](./data-model.md) の未決事項で決めます。
- `WeekCommitted` の `contributors` の意味（公開範囲の拡張時に、4 役割以外を取りうるか）。

## 出典

- [ガイド 関数型プログラミング（Kotlin 編）](../../reference/関数型プログラミングガイド_Kotlin編.md) 第 3 章（型で表すエラー）、第 6 章（代数構造）、第 7 章（アーキテクチャ）
- [beer-game2 ドメインモデル設計](../beer-game-ts/domain-model.md)、[データモデル設計](./data-model.md)
- [要件定義](../../requirements/beer-game-ts/requirements_definition.md)、[システムユースケース](../../requirements/beer-game-ts/system_usecase.md)、[ユーザーストーリー](../../requirements/beer-game-ts/user_story.md)
- [ADR-004](../../adr/beer-game-ts/004-separate-game-and-session-aggregates.md)、[ADR-005](../../adr/beer-game-ts/005-role-results-and-sql-read-models.md)、[ADR-007](../../adr/beer-game-ts/007-cascade-deletion-without-queues.md)、[ADR-008](../../adr/beer-game-ts/008-auto-commit-and-event-audit.md)、[ADR-009](../../adr/beer-game-ts/009-credential-key-versions.md)
