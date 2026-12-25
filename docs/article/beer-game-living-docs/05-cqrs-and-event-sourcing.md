---
type: Article
title: "5. CQRS とイベントソーシング"
description: "4 言語の CQRS とイベントソーシングのツアーを並べ、事実が状態の正本か、読み取りは何で作るかを比べる。"
tags: [article, living-documentation]
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-12-24T11:00:00Z }
---

# 5. CQRS とイベントソーシング

2 本のツアー（`cqrs-tour.md`、`event-sourcing-tour.md`）は、4 言語の**設計の違いが最も大きく出る**ところです。ツアーは、同じ問いに答えます。「命令は、どこで事実になるか」「状態は、どう取り戻すか」「読み取りは、何から作るか」。

## 3 つの設計

| 観点 | Kotlin | Rust | Scala | TypeScript |
| :--- | :--- | :--- | :--- | :--- |
| 事実の置き場 | イベントストア（正本） | イベントストア（正本） | イベントストア（正本） | 追記専用の監査の記録 |
| 状態の取り戻し方 | イベントの畳み込み | イベントの畳み込み | イベントの再生 | 集約の行から読み戻す |
| 読み取りモデル | 投影の表 | 投影の表 | 再生で作る | 週結果の行を SQL で読む |
| ツアーの段数（CQRS／ES） | 9／9 | 9／9 | 6／8 | 9／7 |

### Kotlin と Rust: 投影の表を持つ

2 言語は、ほぼ同じ形です。

```mermaid
graph LR
    C[コマンド] --> D[decide<br/>事実を決める]
    D --> E[(イベントストア<br/>正本)]
    E -- 同じトランザクション --> P[投影の更新]
    P --> R[(投影の表)]
    Q[問い合わせ] --> R
```

CQRS のツアーの見どころは、次の順です。

| 段 | Kotlin | Rust |
| :--- | :--- | :--- |
| 1 | `Route.commandRoutes`（HTTP の入口） | `decide`（HTTP の入口） |
| 2 | `Ports.runCommand` | `execute_decision` |
| 3 | `decideSession`（規則） | `decide_session`（規則） |
| 4 | `JdbcEventStore`（追記） | `PgEventStore`（追記） |
| 5 | `Projections`（どの事実を、どの投影が読むか） | `session_statements`（事実から、投影の表への書き込みを導く） |
| 6 | `JdbcProjectionWriter` | `run_statement` |
| 7〜9 | `Route.queryRoutes` → `Ports.snapshot` → `JdbcProjectionReader` | `session_state` → `session_snapshot` → `session_view` |

Rust は、投影の更新を**純粋な関数**にしています。`session_statements` が、事実から「SQL と束縛値」を導き、`run_statement` が実行します。投影の更新が、追記と**同じトランザクション**で行われる点は、2 言語で同じです。

イベントソーシングのツアーでは、2 言語とも**型の進化に耐える仕組み**が見どころに入ります。

| 仕組み | Kotlin | Rust |
| :--- | :--- | :--- |
| 事実に付ける情報（版・操作者・時刻） | `EventEnvelope`（封筒） | （専用の見どころなし） |
| 事実の符号化と復号 | `EventCodec`。旧い版は、アップキャストで新しい版へ変換して読む | `SessionCodec`（`encode`・`decode`） |
| 古い版の読み替え | `EventCodec` の中 | `upcast`（独立した関数） |
| 投影の作り直し | `JdbcProjectionMaintenance` | `rebuild_in` |

どちらも、**残した事実は書き換えません**。形の変更は、版と変換で吸収します。投影は、事実から作り直せるので、壊れても復元できます。

### Scala: 再生で読む

Scala は、投影の表を持ちません。読み取りは、**イベントを再生して状態を作ります**。

| 段 | 見どころ |
| :--- | :--- |
| CQRS の 6 段 | `Routes.httpApp` → `Api.saveDecision` → `Session.handle` → `DoobieEventStore` → `Api.sessionStateView` → `Application.sessionState` |
| ES の 8 段 | `Session.handle`、`SessionEvent`、`Application.handleSession`、`DoobieEventStore`、`EventCodecs`、`Replay.session`、`SessionEvents.apply`、`Application.sessionState` |

CQRS のツアーが 6 段と短いのは、投影の更新と読み取りの 3 段（Kotlin・Rust の 5〜9 段）が無いからです。書く側と読む側の**分離は、命令と問い合わせの経路が別**であることで保っています。読み取りの状態は、そのつど再生で作ります。

投影の表を持たないことは、単純さの利点です。一方、**読み取りの形をイベントの再生とは別に最適化できません**。その選択は、`events.md` の冒頭に「Scala 版は投影の表を持たず、読み取りはイベントの再生で状態を作る」と書いてあります。

### TypeScript: 監査の記録としての事実

TypeScript は、完全なイベントソーシングを採りません。設計書（`architecture-backend.md`）が「追記専用のイベントを監査の記録」と位置づけています。

イベントソーシングのツアーの題は、「イベントソーシング（監査の記録としての事実）」です。7 段は、次のとおりです。

| 区分 | 見どころ |
| :--- | :--- |
| 事実を決める | `saveDecision`（関数）、`SessionEvent`（型） |
| 事実を残す | `saveDecision`（メソッド）、`EventLog`（型）、`PgEvents`（クラス） |
| 状態を取り戻す | `loadSession`（関数）、`PgSessions`（クラス） |

「状態を取り戻す」の段は、**事実の畳み込みではなく、集約の行を読み戻します**。`PgSessions` が、状態の正本です。

CQRS のツアーも、9 段のうち「保存と読み取りモデル」で `PgUnitOfWork`・`PgSessions`・`PgEvents` を挙げ、「問い合わせ側」で `registerApiV1Reads`・`getReview`・`PgReviewReader` を挙げます。`PgReviewReader` は、投影ではなく、**週結果の行を SQL で読みます**。

## 振る舞いの図: 発注の保存から、状態の表示まで

同じ「発注を保存し、状態を見る」を、3 つの設計で描きます。見どころ（ツアーのステップ）の名前を使っています。

**Kotlin・Rust**（事実が正本。投影の表を読む）:

```mermaid
sequenceDiagram
    participant C as クライアント
    participant H as HTTP の入口
    participant A as アプリケーション
    participant D as decide（核）
    participant S as イベントストア
    participant P as 投影の表
    C->>H: 発注を保存
    H->>A: コマンドを渡す
    A->>S: 事実の列を読む
    A->>D: 状態とコマンド
    D-->>A: 事実のリスト、または誤り
    A->>S: 事実を追記
    A->>P: 同じトランザクションで投影を更新
    C->>H: 状態を問い合わせる
    H->>P: 投影を読む
    P-->>C: 役割別の状態
```

**Scala**（事実が正本。読むときに再生する）:

```mermaid
sequenceDiagram
    participant C as クライアント
    participant H as Routes
    participant A as Api と Application
    participant D as Session.handle
    participant S as DoobieEventStore
    C->>H: 発注を保存
    H->>A: saveDecision
    A->>D: 状態とコマンド
    D-->>A: 事実のリスト
    A->>S: 事実を追記
    C->>H: 状態を問い合わせる
    H->>A: sessionStateView
    A->>S: 事実の列を読む
    A->>A: Replay.session で畳み込む
    A-->>C: 状態
```

**TypeScript**（集約の行が正本。事実は記録）:

```mermaid
sequenceDiagram
    participant C as クライアント
    participant A as application
    participant D as saveDecision（ドメイン）
    participant SR as sessions（集約の行）
    participant ER as events（監査の記録）
    participant RR as PgReviewReader
    C->>A: 発注を保存
    A->>SR: findByGame で集約を読む
    A->>D: 集約と入力
    D-->>A: 新しい集約と事実
    A->>SR: save（版を確かめて更新）
    A->>ER: append（事実を記録）
    C->>A: 結果を問い合わせる
    A->>RR: 週結果の行を SQL で読む
    RR-->>C: 結果
```

図の読み方:

- Kotlin・Rust は、**書く経路と読む経路が、投影の表を境に分かれます**。書くたびに投影を更新するので、読むのは速く、再生が要りません。
- Scala は、**読むときに事実を読み、畳み込んで状態を作ります**。投影の更新は図にありません。
- TypeScript は、**事実の追記が、保存の後ろ**にあります。状態は集約の行から取り、事実は状態の作り方に関わりません。
- 3 つとも、核（`decide`・`handle`・`saveDecision`）は、データベースを知りません。副作用は、アプリケーションが受け持ちます。

## 状態の遷移（Kotlin・Rust・Scala）

進行（session）の状態は、3 つの形です。Scala の定義（`Session.scala`）が、そのまま遷移を表します。

```scala
enum SessionState:
  case NotStarted
  case Active(data: SessionData, version: StreamVersion)
  case Ended(data: SessionData, version: StreamVersion)
```

```mermaid
stateDiagram-v2
    [*] --> NotStarted
    NotStarted --> Active: SessionStarted
    Active --> Active: DecisionSaved / WeekCommitted / SessionPaused / SessionResumed
    Active --> Ended: SessionEnded
    Ended --> [*]
```

図の読み方:

- `Active` と `Ended` だけが、データと版を持ちます。`NotStarted` は何も持ちません。
- 一時停止は、独立した状態ではなく、`Active` の中のデータの 1 項目です（`pausedData()` が、停止中のデータを取り出します）。
- 状態を取り戻す畳み込みは、この遷移を、事実の列で順にたどることです。

## コードで読む: 事実を決める、事実から状態を取り戻す

### 事実を決める（`decide`）

状態とコマンドから、**事実のリストか誤り**を返す関数です。状態は書き換えません。

**Kotlin**（`Session.kt`）:

```kotlin
fun decideSession(
    state: SessionState,
    command: SessionCommand,
): Either<SessionError, List<SessionEvent>> =
    either {
        when (command) {
            is SessionCommand.SaveDecision -> {
                state.withAutoCommit(saveDecisionEvents(state.activeData().bind(), command))
            }

            is SessionCommand.CommitWeek -> {
                commitWeekEvents(state.activeData().bind(), command)
            }
```

**Rust**（`crates/domain/src/session.rs`）:

```rust
pub fn decide_session(
    state: &SessionState,
    command: &SessionCommand,
) -> Result<Vec<SessionEvent>, SessionError> {
    match command {
        SessionCommand::SaveDecision {
            actor,
            role,
            requested_week,
            quantity,
            expected_decision_version,
            ..
        } => save_decision_events(
            state.active_data()?,
            actor,
            *role,
            *requested_week,
            *quantity,
            *expected_decision_version,
        ),
```

**Scala**（`domain/src/main/scala/bgs/domain/Session.scala`）:

```scala
def handle(
    state: SessionState,
    command: SessionCommand
): Either[SessionError, List[SessionEvent]] =
  activeData(state).flatMap { data =>
    command match
      case c: SessionCommand.SaveDecision        => saveDecisionEvents(data, c)
      case c: SessionCommand.CommitWeek          => commitWeekEvents(data, c)
      case c: SessionCommand.SetCommitMode       => setCommitModeEvents(data, c)
      case c: SessionCommand.PauseSession        => pauseEvents(data, c)
      case c: SessionCommand.ResumeSession       => resumeEvents(data, c)
      case c: SessionCommand.SubmitProxyDecision => proxyEvents(data, c)
  }
```

読みどころ:

- 3 言語とも、戻り値の型が `Either`（Rust は `Result`）で、**失敗が型に出ます**。例外を投げません。
- Kotlin は Arrow の `either { … }` ブロックと `.bind()` で、失敗を早期に返します。Rust は `?` 演算子です。Scala は `flatMap` です。**同じ「失敗なら先へ進まない」を、3 つの書き方**で表しています。
- Rust だけ、`match` の腕で `actor`・`role` などを**構造分解**します（`..` で残りを捨てる）。Kotlin と Scala は、コマンドをそのまま補助関数へ渡します。
- Scala の `handle` は、`SessionCommand` の全部の型を並べます。`-Werror` と合わせて、**命令を足したときに、腕の足し忘れをコンパイラが見つけます**（`sealed` の網羅性検査）。

### 状態を取り戻す（`evolve` と畳み込み）

**Rust**（`session.rs`）: `evolve_session` が 1 件の事実を適用し、`replay_session` が畳み込みます。

```rust
pub fn replay_session(events: &[SessionEvent]) -> (SessionState, Vec<usize>) {
    events.iter().enumerate().fold(
        (SessionState::NotStarted, Vec::new()),
        |(state, mut ignored), (index, event)| {
            let next = evolve_session(state, event);
            if next.is_ignored() {
                ignored.push(index);
            }
            (next.into_state(), ignored)
```

**Scala**（`Foundation.scala`）:

```scala
object Replay:
  def session(events: List[SessionEvent]): Replayed[SessionState] =
    events.foldLeft(Replayed[SessionState](SessionState.NotStarted, Nil)) { (acc, event) =>
      val next = SessionEvents.apply(acc.state, event)
      if next.version == acc.state.version then
        Replayed(
          next,
          acc.invalid :+ InvalidTransition(StreamType.Session, acc.state.name, event.name)
        )
      else Replayed(next, acc.invalid)
    }
```

**Kotlin**（`SessionEvolve.kt`）:

```kotlin
fun evolveSession(
    state: SessionState,
    event: SessionEvent,
): SessionState =
    when (event) {
        is SessionEvent.SessionStarted -> {
            state.started(event)
        }

        is SessionEvent.SessionPaused -> {
            state.paused()
        }
```

読みどころ:

- 初期状態 `NotStarted` から、**事実を 1 件ずつ適用する畳み込み**（`fold`・`foldLeft`）で、現在の状態になります。保存された「状態」は要りません。
- Rust と Scala は、**適用できなかった事実**を集めて返します（Rust は `ignored` の添字、Scala は `invalid` の `InvalidTransition`）。壊れた事実の列を、黙って飲み込みません。
- Scala は「版が進まなかったか」で、適用の成否を判定します（`next.version == acc.state.version`）。

### 投影を作る（Rust）

Rust は、事実から投影の表への書き込みを、**純粋な関数**で導きます（`crates/adapter-persistence/src/projection.rs`）。

```rust
pub fn session_statements(game: Uuid, event: &SessionEvent) -> Vec<Statement> {
    match event {
        SessionEvent::SessionStarted { initial_states, .. } => {
            let mut statements = vec![st(
                "INSERT INTO session_overview (game_id, status, week, submitted_role_count, started_at) \
                 VALUES ($1, 'ACTIVE', 1, 0, now())",
                vec![Bind::Uuid(game)],
            )];
            statements.extend(states_statements(game, initial_states, &Bind::Int(1)));
            statements
        }
```

読みどころ:

- 戻り値は `Vec<Statement>`（SQL と束縛値の組）で、**関数自身はデータベースに触れません**。実行は `run_statement` が受け持ちます。試験では、事実を渡して、返る SQL を比べるだけで済みます。
- 束縛値を `Bind::Uuid(game)` のように型で表し、SQL への文字列の連結を避けています。

### TypeScript: 保存してから、事実を追記する

TypeScript は、状態を畳み込みで作りません。`application/index.ts` の `changeSession` は、**集約を保存し、その後で事実を追記**します。

```typescript
function changeSession(
  input: { token: string; gameId: string },
  operate: (session: Session, actor: Actor) => SessionOutcome,
): Promise<Session> {
  return uow.run(async (repos) => {
    const principal = await authenticate(repos, input.token, input.gameId);
    const session = await loadSession(repos, input.gameId);
    const { session: next, events } = operate(session, actorOf(principal));
    await repos.sessions.save(next, session.version);
    await repos.events.append(input.gameId, events);
    return next;
  });
}
```

`loadSession` は、事実を再生せず、集約の行を読みます。

```typescript
async function loadSession(repos: Repositories, gameId: string) {
  const session = await repos.sessions.findByGame(gameId);
  if (!session) throw new NotFoundError('ゲームはまだ開始されていません');
  return session;
}
```

読みどころ:

- `repos.sessions.save(next, session.version)` が**状態の正本**です。第 2 引数の版は、同時更新の検出（楽観ロック）に使います。
- `repos.events.append(…)` は、その後ろにあります。事実は、**状態を決めるためではなく、記録のために**追記します。
- 全体が `uow.run(…)` の中にあり、保存と追記が同じトランザクションに入ります。

## 3 つの設計の比べ方

| 設計 | 得るもの | 手放すもの |
| :--- | :--- | :--- |
| 投影の表（Kotlin・Rust） | 読み取りの形を自由に最適化できる。投影を作り直せる | 投影の更新、符号化、読み替え、作り直しの仕組みが要る |
| 再生（Scala） | 仕組みが少ない | 読み取りが、再生のコストと形に縛られる |
| 集約の行と監査（TypeScript） | 状態の読み書きが素直。既存の知識で足りる | 事実から状態を取り戻せない。過去の状態を再現できない |

**どれが良いかは、この比較では決められません。** 要件（過去の状態の再現が要るか、読み取りの形が頻繁に変わるか）で決まります。ここでは、**生成物が、その選択を正直に映している**ことを確かめました。

## この章のまとめ

- Kotlin と Rust は、事実が状態の正本で、投影の表を持つ。
- Scala は、事実が正本だが、投影を持たず、再生で読む。
- TypeScript は、事実を監査の記録として残し、状態は集約の行から読む。
- どの言語も、ツアーの題と導入文が、その設計を正直に書いている。
