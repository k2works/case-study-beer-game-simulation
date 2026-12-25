---
type: Article
title: "6. ウォーキングスケルトン"
description: "同じ縦の切片を、4 言語のツアーで並べる。Kotlin・Rust・Scala は操作の順、TypeScript は層の順に案内する。"
tags: [article, living-documentation]
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-12-24T11:00:00Z }
---

# 6. ウォーキングスケルトン

ウォーキングスケルトンは、**最初に動かす、縦に細い 1 本**です。beer-game では、1 ゲーム・4 役割・1 週の切片を指します。ツアー（`walking-skeleton-tour.md`）は、この 1 本を、どのファイルのどの宣言が受け持つかを順に案内します。

4 言語とも 7 ステップですが、**順の切り方が 2 通り**あります。

## 操作の順（Kotlin・Rust・Scala）

3 言語は、ゲームの流れ（作成 → 参加 → 割り当て → 開始 → 入力 → 確定 → 状態の表示）を、**操作の順**に案内します。

| 段 | 操作 | 発行するイベント | Kotlin | Rust | Scala |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 1 | ゲームを作る | `GameCreated`（EV-G01） | `Ports.createGame` | `create_game` | `Api.createGame` |
| 2 | 参加する | `ParticipantJoined`（EV-G02） | `Ports.joinGame` | `join_game` | `Api.joinGame` |
| 3 | 役割を割り当てる | `RoleAssigned`（EV-G03）。Kotlin と Scala は付け替えの `RoleUnassigned`（EV-G04）も | `Ports.assignRole` | `assign_or_replace_role` | `Api.assignRole` |
| 4 | ゲームを開始する | `GameStarted`（EV-G11）と `SessionStarted`（EV-S01） | `Ports.startGame` | `start_game` | `Api.startGame` |
| 5 | 発注量を保存する | `DecisionSaved`（EV-S05） | `Ports.saveDecision` | `save_decision` | `Api.saveDecision` |
| 6 | 週を確定する | `WeekCommitted`（EV-S08） | `Ports.commitWeek` | `commit_week` | `Api.commitWeek` |
| 7 | 状態を表示する | （読み取り） | `Ports.snapshot` | `session_state` | `Api.sessionStateView` |

各ステップには、**HTTP の API**（例: `POST /games`）と、**発行するイベントの ID** が付きます。イベント一覧（3 章）と、ツアーが、イベントの ID でつながります。

名前の付け方は、言語の流儀どおりです。Kotlin は `Ports`（アプリケーションのポートを束ねたオブジェクト）、Scala は `Api`、Rust は自由関数です。Rust の API は `POST /api/v1/games` のように `/api/v1` が付きます。

## 層の順（TypeScript）

TypeScript のツアーは、操作ではなく**層**の順に案内します。

| 区分 | ステップ | 見どころ |
| :--- | :--- | :--- |
| 入口 | 1 | `registerApiV1Commands` |
| 入口 | 2 | `buildServer` |
| ユースケース | 3 | `createApplication` |
| ドメイン | 4 | `saveDecision` |
| ドメイン | 5 | `commitWeek` |
| ドメイン | 6 | `simulateWeek` |
| 永続化 | 7 | `PgUnitOfWork` |

切片も、少し違います。TypeScript の切片は、**発注の保存から週の確定まで**です。作成・参加・割り当て・開始は、ツアーに含めません。

| 観点 | Kotlin・Rust・Scala | TypeScript |
| :--- | :--- | :--- |
| 切片の範囲 | 作成から状態の表示まで | 発注の保存から週の確定まで |
| 順 | 操作の順 | 層の順（入口 → ユースケース → ドメイン → 永続化） |
| 読み手に答える問い | 「ゲームは、どう進むか」 | 「1 つの操作は、どの層を通るか」 |

## 同じ「1 週の確定」を、4 言語で追う

「週を確定する」のステップを、言語ごとに並べます。

| 言語 | 入口 | 規則 | 計算 |
| :--- | :--- | :--- | :--- |
| Kotlin | `Ports.commitWeek` | `decideSession`（イベントを決める） | `simulateWeek` |
| Rust | `commit_week` | `decide_session` | `simulate_week` |
| Scala | `Api.commitWeek` | `Session.handle` | `simulateWeek` |
| TypeScript | `commitWeek`（ドメイン） | `saveDecision`・`commitWeek` | `simulateWeek` |

**計算（`simulateWeek`）が、どの言語でも同じ名前の純粋関数**であることがわかります。副作用の無い計算を核に置く設計が、4 言語で保たれています。

## 振る舞いの図: 縦の 1 本

ツアーの 7 ステップは、1 本の縦の流れです。

```mermaid
sequenceDiagram
    participant C as クライアント
    participant H as HTTP の入口
    participant A as アプリケーション
    participant D as 核（決める）
    participant S as 保存
    C->>H: 1 ゲームを作る
    H->>A: createGame
    A->>D: 設定の検証と資格の発行
    A->>S: GameCreated
    C->>H: 2〜4 参加・割り当て・開始
    A->>S: ParticipantJoined / RoleAssigned / GameStarted と SessionStarted
    C->>H: 5 発注量を保存
    A->>D: saveDecision
    A->>S: DecisionSaved
    C->>H: 6 週を確定
    A->>D: commitWeek と simulateWeek
    A->>S: WeekCommitted
    C->>H: 7 状態を表示
    A-->>C: 役割別の状態
```

図の読み方:

- 縦に並ぶ参加者（入口・アプリケーション・核・保存）が、そのまま**層**です。ステップごとに、層を通って下りて、また戻ります。
- 核が呼ばれるのは、**規則を判断するステップ**（作成・保存・確定）です。参加や状態の表示は、ほぼ入口と保存だけで済みます（図では詳細を省いています）。
- TypeScript のツアーは、このうち 5〜6（発注の保存と週の確定）に絞り、層の順に並べます。

## 計算の流れ（TypeScript の実装から）

`simulateWeek` の中身は、役割ごとに次の順で進みます。コードのコメント（`BR-05`〜`BR-09`）が、設計書の業務ルールの番号です。

```mermaid
flowchart LR
    R[入荷 received] --> AV[手持ち available = 在庫 + 入荷]
    DM[受注 demand] --> OW[出荷すべき量 owed = 受注残 + 受注]
    AV --> SH[出荷 ship = min available owed]
    OW --> SH
    AV --> EI[期末在庫 = max 0 available - owed]
    OW --> EI
    AV --> EB[期末受注残 = max 0 owed - available]
    OW --> EB
    EI --> CO[週の費用 = 期末在庫 x 保管費 + 期末受注残 x 欠品費]
    EB --> CO
```

図の読み方:

- 入力は、**入荷と受注**の 2 つです。ここから出荷・在庫・受注残・費用が、順に決まります。
- 出荷は、手持ちと出荷すべき量の**小さいほう**です（BR-07）。足りない分は、期末の受注残になります。
- 4 言語とも同じ業務ルールですが、計算を書き下す形は違います（次の節）。

## コードで読む: 計算の核 `simulateWeek`

4 言語の `simulateWeek` は、最も読み比べに向く部分です。同じ業務ルール（出荷・在庫・受注残・費用）を、別の言語で書いています。

**Kotlin**（`domain/src/main/kotlin/beergame/domain/SimulateWeek.kt`）:

```kotlin
fun simulateWeek(
    settings: SimulationSettings,
    week: Week,
    states: RoleMap<RoleState>,
    decisions: RoleMap<Quantity>,
): WeekOutcome {
    val fulfilments = states.map { _, state -> fulfil(state, settings.costPolicy) }
    val results =
        states.map { role, state ->
            val f = fulfilments[role]
            RoleWeekResult(
                orders = state.orders,
                shipped = f.shipped,
                ordered = decisions[role],
                endingInventory = f.endingInventory,
                endingBacklog = f.endingBacklog,
                weeklyCost = f.weeklyCost,
                cumulativeCost = state.cumulativeCost + f.weeklyCost,
            )
        }
```

**Rust**（`crates/domain/src/simulate.rs`）:

```rust
pub fn simulate_week(
    settings: &SimulationSettings,
    week: Week,
    states: &RoleMap<RoleState>,
    decisions: &RoleMap<Quantity>,
) -> WeekOutcome {
    let fulfilments = states.map(|_, state| fulfil(state, &settings.cost_policy));
    let results = states.map(|role, state| {
        let f = fulfilments.get(role);
        RoleWeekResult {
            orders: state.orders,
            shipped: f.shipped,
            ordered: *decisions.get(role),
            ending_inventory: f.ending_inventory,
            ending_backlog: f.ending_backlog,
            weekly_cost: f.weekly_cost,
            cumulative_cost: state.cumulative_cost.plus(f.weekly_cost),
        }
    });
```

**Scala**（`domain/src/main/scala/bgs/domain/Simulation.scala`）:

```scala
def simulateWeek(
    settings: SimulationSettings,
    week: Week,
    states: RoleMap[RoleState],
    decisions: RoleMap[Quantity]
): WeekOutcome =
  val fulfilments = states.map((_, state) => fulfil(state, settings.costPolicy))
  val results = states.map { (role, state) =>
    val f = fulfilments(role)
    RoleWeekResult(
      orders = state.orders,
      shipped = f.shipped,
      ordered = decisions(role),
      endingInventory = f.endingInventory,
      endingBacklog = f.endingBacklog,
      weeklyCost = f.weeklyCost,
      cumulativeCost = state.cumulativeCost + f.weeklyCost
    )
  }
```

**TypeScript**（`apps/beer-game-ts/src/domain/simulate-week.ts`）:

```typescript
export function simulateWeek(
  prior: RoleStates,
  customerDemand: number,
  decisions: Readonly<Record<Role, number>>,
  settings: WeekSettings,
): { states: RoleStates; results: WeekResults } {
  const states = {} as Record<Role, RoleState>;
  const results = {} as Record<Role, RoleWeekResult>;
  const shipped = {} as Record<Role, number>;

  for (const role of ROLES) {
    const s = prior[role];
    const received = s.incomingGoods[0] ?? 0;
    const downstream = downstreamOf(role);
    const demand = downstream
      ? (prior[downstream].outgoingOrders[0] ?? 0)
      : customerDemand;

    const available = s.inventory + received; // BR-05
    const owed = s.backlog + demand; // BR-06
    const ship = Math.min(available, owed); // BR-07
    const endingInventory = Math.max(0, available - owed); // BR-08
    const endingBacklog = Math.max(0, owed - available);
```

読みどころ:

- **Kotlin・Rust・Scala は、ほぼ行ごとに対応**します。`states.map { role, state -> … }` で役割ごとの結果を作り、`RoleWeekResult` を組み立てます。違いは、Rust が `&`（借用）と `.get(role)`、`.plus(…)` を使うこと、Scala と Kotlin が `+` を使うこと（値オブジェクトに演算子を定義している）です。
- **TypeScript は、別の書き方**です。`for … of ROLES` で順に回し、空のオブジェクト（`{} as Record<Role, …>`）へ代入します。数値は素の `number` で、`Math.min`・`Math.max` で計算します。
- TypeScript の `s.incomingGoods[0] ?? 0` は、`tsconfig.json` の `noUncheckedIndexedAccess` の効果です。配列の添字アクセスは `undefined` かもしれないので、既定値を書かないとコンパイルが通りません。
- TypeScript の行末の `// BR-05` は、設計書の業務ルールの番号です。コードから設計書へ戻る手がかりを、**コメントで残しています**。
- 4 言語とも、`simulateWeek` は**時刻・乱数・データベースを引数にも戻り値にも持ちません**。同じ入力は同じ結果になります（ゴールデンテスト `SimulateWeekGoldenSpec` が、Kotlin にあります）。

## この章のまとめ

- 4 言語とも、7 ステップのツアーを持つ。
- Kotlin・Rust・Scala は操作の順、TypeScript は層の順に案内する。切片の範囲も違う。
- 週の計算は、4 言語とも `simulateWeek`（Rust は `simulate_week`）という純粋関数である。
