---
type: Design
title: "サイトシーイング・マップ（生成）: DDD"
description: "ドメイン駆動設計（戦略的設計と戦術的設計）の見どころを、注釈 // @landmark から動的に選び出し、順序なしで区分ごとに示す。まず見るべき場所の地図。手で編集しない。"
tags: [design, generated]
status: draft
---

# サイトシーイング・マップ（生成）: DDD

この文書は、コードの注釈とソースから生成した。手で編集しない（試験 `LivingDocsSpec` が、コードとの不一致で失敗する）。再生成: `just livingdoc`（`apps/beer-game-scala` で実行）。

このアプリケーションの設計は、**戦略的設計（言葉と、力を注ぐ場所）と、戦術的設計（モデルの部品）**で読む。まず見るべき場所を、6 つに絞って示す。
見どころは、注釈 `// @landmark` を付けた要素を、ソースの走査で集めたもの（名前や場所は名指ししない）。
順序は付けない（処理の流れを順にたどるには、[ガイドツアー](./cqrs-tour.md)を使う）。

## 全体の構成

見どころを、区分ごとの枠に並べる（順序は付けない。枠の間に矢印は引かない）。

```plantuml
@startuml
left to right direction
package "戦略的設計" {
  [Role] as L1
  [simulateWeek] as L2
}
package "戦術的設計" {
  [Quantity] as L3
  [Session.handle] as L4
  [SessionEvent] as L5
  [SessionState] as L6
}
@enduml
```

### 戦略的設計

業務の言葉をそろえ、力を注ぐ場所（中核）を決める。何を作り込み、何を割り切るかの判断

#### `Role`（型）

ユビキタス言語。業務の言葉（役割）を型にし、コードと会話の言葉をそろえる。用語集は、注釈からここへ戻れる

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Role.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Role.scala)

#### `simulateWeek`（関数）

中核の識別。設計書の境界付けられたコンテキストの分類で「中核」とされた計算に力を注ぎ、周辺は薄く保つ

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Simulation.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Simulation.scala)

### 戦術的設計

モデルの部品。集約・値オブジェクト・ドメインイベント・ドメインサービス

#### `Quantity`（型）

値オブジェクト。0〜1000 の整数という不変条件を、生成の時点で守る。範囲外の値は、型として存在できない

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Values.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Values.scala)

#### `Session.handle`（関数）

集約の規則。状態とコマンドから、事実の列か業務の失敗を返す（decide）。永続化も時刻も知らない

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala)

#### `SessionEvent`（型）

ドメインイベント。起きた事実を過去形で表す。規則を持たず、決めた結果だけを運ぶ

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala)

#### `SessionState`（型）

集約の状態。状態を保存せず、事実（イベント）の畳み込みで取り戻す。進行中の週・入力・停止の有無がここにある

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala)
