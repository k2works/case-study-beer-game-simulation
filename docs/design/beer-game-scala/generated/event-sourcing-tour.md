---
type: Design
title: "ガイドツアー（生成）: イベントソーシング"
description: "状態を保存せず、事実（イベント）だけを残し、再生して状態を取り戻す流れを、注釈 // @tour から動的に選び出して案内する。手で編集しない。"
tags: [design, generated]
status: draft
---

# ガイドツアー（生成）: イベントソーシング

この文書は、コードの注釈とソースから生成した。手で編集しない（試験 `LivingDocsSpec` が、コードとの不一致で失敗する）。再生成: `just livingdoc`（`apps/beer-game-scala` で実行）。

状態を保存せず、事実（イベント）だけを残して、再生で状態を取り戻す流れを、事実を決める → 事実を残す → 状態を取り戻すの順に案内する。（8 ステップ）
ステップは、注釈 `// @tour` を付けた要素を、ソースの走査で集めて、rank の順に並べたもの（名前や場所は名指ししない）。
各ステップの説明は、注釈から取り出す。コマンドとイベントの対応は[イベント一覧](./events.md)を参照する。

## 全体の流れ

図の矢印は、読む順序を示す（実行時の呼び出しの順とは限らない。たとえば、問い合わせ側はイベントを読むだけで、書き込みの後続ではない）。

```plantuml
@startuml
left to right direction
package "事実を決める" {
  rectangle "10. Session.handle" as S1
  rectangle "20. SessionEvent" as S2
}
package "事実を残す" {
  rectangle "30. Application.handleSession" as S3
  rectangle "40. DoobieEventStore" as S4
  rectangle "50. EventCodecs" as S5
}
package "状態を取り戻す" {
  rectangle "60. Replay.session" as S6
  rectangle "70. SessionEvents.apply" as S7
  rectangle "80. Application.sessionState" as S8
}
S1 --> S2
S2 --> S3
S3 --> S4
S4 --> S5
S5 --> S6
S6 --> S7
S7 --> S8
@enduml
```

### 事実を決める

#### 10. `Session.handle`（関数）

状態とコマンドから、起きた事実（イベント）を決める。状態は更新せず、事実だけを返す

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala)

#### 20. `SessionEvent`（型）

事実（イベント）の型。状態ではなく、起きたことだけを残す。`name` が保存時の種別になり、再生はこの列から状態を取り戻す

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala)

### 事実を残す

#### 30. `Application.handleSession`（関数）

読む → 決める（純粋）→ 追記する、を 1 つのトランザクションで行う。決めた事実だけを追記し、追記の競合は読み直して再試行する

場所: [`apps/beer-game-scala/application/src/main/scala/bgs/application/Application.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/application/src/main/scala/bgs/application/Application.scala)

#### 40. `DoobieEventStore`（型）

事実を追記専用で保存する。状態の列は無く、この列が唯一の正本になる

場所: [`apps/beer-game-scala/adapter-persistence/src/main/scala/bgs/adapter/persistence/DoobieEventStore.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/adapter-persistence/src/main/scala/bgs/adapter/persistence/DoobieEventStore.scala)

#### 50. `EventCodecs`（型）

事実と JSON の相互変換。値オブジェクトは復元時に検証し、不正な値は読み込めない。保存の形はアップキャストで世代をそろえる

場所: [`apps/beer-game-scala/adapter-persistence/src/main/scala/bgs/adapter/persistence/EventCodecs.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/adapter-persistence/src/main/scala/bgs/adapter/persistence/EventCodecs.scala)

### 状態を取り戻す

#### 60. `Replay.session`（関数）

事実の列を最初から再生して、いまの状態を作る。decide が作らない列（不正な遷移）は、状態を変えずに数えて返す

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Foundation.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Foundation.scala)

#### 70. `SessionEvents.apply`（関数）

事実を 1 つずつ状態へ適用する（evolve）。規則は持たず、確定済みの結果をそのまま採用する

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala)

#### 80. `Application.sessionState`（関数）

保存済みのイベントを読み、再生して、いまの状態を返す。状態そのものは保存していない

場所: [`apps/beer-game-scala/application/src/main/scala/bgs/application/Application.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/application/src/main/scala/bgs/application/Application.scala)
