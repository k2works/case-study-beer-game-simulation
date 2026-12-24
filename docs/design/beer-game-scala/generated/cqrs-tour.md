---
type: Design
title: "ガイドツアー（生成）: CQRS"
description: "コマンド側・イベントの保存・問い合わせ側の流れを、注釈 // @tour から動的に選び出し、rank の順に案内する。処理の流れを追いたい開発者が、順に読む入口になる。手で編集しない。"
tags: [design, generated]
status: draft
---

# ガイドツアー（生成）: CQRS

この文書は、コードの注釈とソースから生成した。手で編集しない（試験 `LivingDocsSpec` が、コードとの不一致で失敗する）。再生成: `just livingdoc`（`apps/beer-game-scala` で実行）。

処理の流れを、コマンド側 → イベントの保存 → 問い合わせ側の順に案内する（Scala 版の読み取りは、投影の表ではなくイベントの再生）。（6 ステップ）
ステップは、注釈 `// @tour` を付けた要素を、ソースの走査で集めて、rank の順に並べたもの（名前や場所は名指ししない）。
各ステップの説明は、注釈から取り出す。コマンドとイベントの対応は[イベント一覧](./events.md)を参照する。

## 全体の流れ

図の矢印は、読む順序を示す（実行時の呼び出しの順とは限らない。たとえば、問い合わせ側はイベントを読むだけで、書き込みの後続ではない）。

```plantuml
@startuml
left to right direction
package "コマンド側" {
  rectangle "10. Routes.httpApp" as S1
  rectangle "20. Api.saveDecision" as S2
  rectangle "30. Session.handle" as S3
}
package "イベントの保存" {
  rectangle "40. DoobieEventStore" as S4
}
package "問い合わせ側" {
  rectangle "50. Api.sessionStateView" as S5
  rectangle "60. Application.sessionState" as S6
}
S1 --> S2
S2 --> S3
S3 --> S4
S4 --> S5
S5 --> S6
@enduml
```

### コマンド側

#### 10. `Routes.httpApp`（関数）

HTTP の入口。経路と本文の形を検証し、資格・冪等性・Origin の検査を通して、ユースケースを呼ぶ。失敗は problem+json に写す

場所: [`apps/beer-game-scala/adapter-http/src/main/scala/bgs/adapter/http/Routes.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/adapter-http/src/main/scala/bgs/adapter/http/Routes.scala)

#### 20. `Api.saveDecision`（関数）

ユースケース。呼び出した人の資格から役割を決め、ドメインの規則（decide）を呼び、決まった事実を追記する。規則そのものは持たない

場所: [`apps/beer-game-scala/application/src/main/scala/bgs/application/Api.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/application/src/main/scala/bgs/application/Api.scala)

#### 30. `Session.handle`（関数）

規則の判断。現在の状態とコマンドから、事実（イベント）か業務の失敗を決める。ここは問い合わせを知らない

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala)

### イベントの保存

#### 40. `DoobieEventStore`（型）

事実（イベント）を追記して残す。追記専用で、期待する版が現在と違えば競合として返し、更新も削除もしない

場所: [`apps/beer-game-scala/adapter-persistence/src/main/scala/bgs/adapter/persistence/DoobieEventStore.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/adapter-persistence/src/main/scala/bgs/adapter/persistence/DoobieEventStore.scala)

### 問い合わせ側

#### 50. `Api.sessionStateView`（関数）

状態の表示。呼び出した人ごとに見せる範囲を絞って返す（参加者は自分の役割だけ）。何も追記せず、書き込みの後続でもない

場所: [`apps/beer-game-scala/application/src/main/scala/bgs/application/Api.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/application/src/main/scala/bgs/application/Api.scala)

#### 60. `Application.sessionState`（関数）

読み取りは、保存済みのイベントを再生して状態を作る（Scala 版は投影の表を持たない）。書き込みと違い、何も追記しない

場所: [`apps/beer-game-scala/application/src/main/scala/bgs/application/Application.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/application/src/main/scala/bgs/application/Application.scala)
