---
type: Article
title: "3. イベントと用語"
description: "4 言語のイベント一覧と用語集を比べ、実装の進み具合の差と、設計書との照合の仕組みを読む。"
tags: [article, living-documentation]
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-12-24T11:00:00Z }
---

# 3. イベントと用語

イベント一覧（`events.md`）と用語集（`glossary.md`）は、8 本のうち**数が最も正直に出る**文書です。設計書の表と突き合わせるので、実装が進んでいない部分は件数の差として見えます。

## イベント一覧の件数

| 言語 | 実装済みイベント | 数え方 |
| :--- | ---: | :--- |
| Kotlin | 23 | `events.md` の `EV-` 行 |
| Rust | 20 | 同上 |
| Scala | 18 | 同上 |
| TypeScript | 14 | 表のデータ行（TypeScript は ID を持たない） |

Kotlin の 23 を基準に、他の言語に無いものを ID で突き合わせます。

| 言語 | Kotlin にあって、その言語に無いイベント |
| :--- | :--- |
| Rust | `EV-G10` `ParticipationRecovered`、`EV-G13` `AutoPlayerAssigned`、`EV-S11` `RoleSwitchedToAuto`（3 件） |
| Scala | 上の 3 件に加え、`EV-G12` `ParticipantReplaced`、`EV-S06` `ProxyDecisionSubmitted`（計 5 件） |

**差は、機能の差です。** 復帰（`ParticipationRecovered`）、自動プレイヤー（`AutoPlayerAssigned`・`RoleSwitchedToAuto`）、開始後の入れ替え（`ParticipantReplaced`）、代理入力（`ProxyDecisionSubmitted`）を、まだ実装していない言語があります。生成物は、これを隠しません。

## イベントの流れ（ゲームの 1 周）

イベント一覧の ID を、起きる順に並べると、ゲームの 1 周になります。ストリームは `game`（EV-G）と `session`（EV-S）の 2 本です。

```mermaid
stateDiagram-v2
    [*] --> 準備中: GameCreated（EV-G01）
    準備中 --> 準備中: ParticipantJoined（EV-G02）
    準備中 --> 準備中: RoleAssigned（EV-G03）
    準備中 --> 進行中: GameStarted（EV-G11）と SessionStarted（EV-S01）
    進行中 --> 進行中: DecisionSaved（EV-S05）
    進行中 --> 進行中: WeekCommitted（EV-S08）
    進行中 --> 終了: SessionEnded（EV-S04）
    終了 --> [*]
```

図の読み方:

- 「準備中」は game ストリーム、「進行中」と「終了」は session ストリームの状態です。`GameStarted` と `SessionStarted` は、**同じ追記**で残ります（events.md の説明）。
- 週の確定（`WeekCommitted`）を繰り返し、最終週の確定と同じ `decide` で `SessionEnded` が出ます（Rust と Kotlin の events.md）。
- 一時停止・再開・代理入力などのイベントは、図では省いています。

## イベントの定義を読む

同じイベント `DecisionSaved`（発注量の保存。EV-S05）を、4 言語で読み比べます。

**Kotlin**（`domain/src/main/kotlin/beergame/domain/Session.kt`）: `sealed` な型の部分型に、注釈 `@EventSpec` を付けます。

```kotlin
@EventSpec("EV-S05", "SaveDecision。進行中、その役割の参加者、意思決定の版が一致")
data class DecisionSaved(
    val week: Week,
    val role: Role,
    val quantity: Quantity,
    val decisionVersion: DecisionVersion,
    val editor: Editor,
```

**Rust**（`crates/domain/src/session.rs`）: `enum` の variant に、doc コメントで `@event` を付けます。

```rust
/// @event EV-S05 | SaveDecision。進行中、その役割の参加者、意思決定の版が一致
DecisionSaved {
    week: Week,
    role: Role,
    quantity: Quantity,
```

**Scala**（`domain/src/main/scala/bgs/domain/Session.scala`）: `enum` の `case` に、行コメントで `// @event` を付けます。

```scala
// @event EV-S05 | SaveDecision。進行中の週に、役割の発注量を保存する（進行役の代理入力も同じイベント。入力した人は editor で区別する）
case DecisionSaved(
    week: Week,
    role: Role,
```

**TypeScript**（`apps/beer-game-ts/src/domain/session.ts`）: 判別付きの union 型で、注釈も ID もありません。

```typescript
export type SessionEvent =
  | { type: 'SessionStarted'; gameId: string; sessionId: string }
  | {
      type: 'DecisionSaved';
      sessionId: string;
      /** 入力した週（出力で、週ごとの意思決定を識別する） */
      week: number;
      role: Role;
      quantity: number;
      savedBy: string;
      version: number;
    }
```

読みどころ:

- Kotlin・Rust・Scala は、**イベントの定義の直前に ID と発生条件**があります。`events.md` の「発生する条件」の列は、この文字列そのものです。
- Kotlin・Rust・Scala の `week`・`role`・`quantity` は、`Week`・`Role`・`Quantity` という**専用の型**です。TypeScript は、`week: number`・`quantity: number` と素の型です。「週に負の値を入れられるか」を、型が守るかどうかの差です（7 章で扱います）。
- Kotlin は `decisionVersion` と `editor` を持ちます。TypeScript は `savedBy` と `version` です。同じ事実を、違う項目の名前で残しています。
- TypeScript は、イベントの ID を持たないので、`events.md` が ID の列を持てません。

## 名前と ID の扱い

生成器は、設計書の「ドメインイベント」の表と、実装の名前を突き合わせます。名前が違うとき、または実装にあって設計書に無いときは、検査が失敗します。

ただし、**設計書の名前をあえて変えた**場合は、注釈で明示すれば通ります。

- Scala: `InvitationRevoked`（設計書: `ObserverInvitationRevoked`）
- Rust: `RoleReplaced`（設計書: `RoleHolderReplaced`）

どちらも、イベント一覧の「イベント」の列に、設計書の名前を添えて載ります。名前の食い違いを、黙って許すのではなく、**書いてあることを条件に許す**仕組みです。

## 設計書にあって、未実装のイベント

Kotlin と Rust の `events.md` は、発生する条件の列に「未実装」と書きます。

| 言語 | 例 |
| :--- | :--- |
| Rust | `EV-G04` `RoleUnassigned`: 単独の `UnassignRole` は未実装。付け替えの解除の側として発生する |
| Rust | `EV-S04` `SessionEnded`: 手動の `EndSession` は未実装。最終週の確定と同じ `decide` で発生する |
| Kotlin | `EV-G04` `RoleUnassigned`: 単独の `UnassignRole` は未実装 |

イベントそのものは実装されていて、**それを起こす命令の一部がまだ無い**、という状態です。

## 投影の列は、Kotlin と Rust にだけある

Kotlin と Rust の `events.md` には、「購読する投影」の列があります。そのイベントを読んで更新する読み取りモデルです。

Scala の `events.md` は、この列を持ちません。冒頭に、理由が書いてあります。

> Scala 版は投影の表を持たず、読み取りはイベントの再生で状態を作る

TypeScript も、投影の列を持ちません。代わりに、「集約」の列と「場所」の列を持ちます。TypeScript のイベントは、追記専用の**監査の記録**であり、状態の読み出しは集約の行から行うためです（5 章で詳しく見ます）。

## 用語集の件数

| 言語 | 用語 |
| :--- | ---: |
| Kotlin | 21 |
| Rust | 11 |
| Scala | 12 |
| TypeScript | 7 |

用語は、注釈 `@Term`（Kotlin）、`@term`（他の 3 言語）で付けます。付ける数に決まりはありません。業務の言葉のうち、**コードの名前と業務の言い方が違うもの**から付けると、用語集が役に立ちます。

## この章のまとめ

- イベントの件数は、23（Kotlin）、20（Rust）、18（Scala）、14（TypeScript）。差は、実装していない機能の差である。
- 設計書と名前が違うときは、注釈で明示すれば通る。黙って食い違うことはできない。
- 「購読する投影」の列は、投影を持つ Kotlin と Rust にだけある。Scala は再生、TypeScript は集約の行で読むため、列を持たない。
