---
type: Design
title: "サイトシーイング・マップ（生成）: アプリケーションアーキテクチャ"
description: "アプリケーションの構造（核の純粋関数と、外側の薄い副作用の層）の見どころを、注釈 // @landmark から動的に選び出し、順序なしで区分ごとに示す。まず見るべき場所の地図。手で編集しない。"
tags: [design, generated]
status: draft
---

# サイトシーイング・マップ（生成）: アプリケーションアーキテクチャ

この文書は、コードの注釈とソースから生成した。手で編集しない（試験 `LivingDocsSpec` が、コードとの不一致で失敗する）。再生成: `just livingdoc`（`apps/beer-game-scala` で実行）。

このアプリケーションの構造は、**核の純粋関数と、外側の薄い副作用の層**。まず見るべき場所を、7 つに絞って示す。
見どころは、注釈 `// @landmark` を付けた要素を、ソースの走査で集めたもの（名前や場所は名指ししない）。
順序は付けない（処理の流れを順にたどるには、[ガイドツアー](./cqrs-tour.md)を使う）。

## 全体の構成

見どころを、区分ごとの枠に並べる（順序は付けない。枠の間に矢印は引かない）。

```plantuml
@startuml
left to right direction
package "核" {
  [Session.handle] as L1
  [simulateWeek] as L2
}
package "境界" {
  [EventStore] as L3
  [Ports] as L4
}
package "組み立て" {
  [Wiring] as L5
}
package "副作用" {
  [DoobieEventStore] as L6
  [Routes] as L7
}
@enduml
```

### 層の間の依存の向き

ビルドの定義（`build.sbt` の `dependsOn`）から導いた、モジュールの依存。内側は、外側を知らない。

- `domain` は、どのモジュールにも依存しない（最も内側）
- `application` は `domain` に依存する
- `adapter-persistence` は `application` に依存する
- `adapter-http` は `application` に依存する
- `app` は `adapter-http`、`adapter-persistence` に依存する

### 核

副作用を持たない純粋な規則。入力から結果を決める。テストが速く、同じ入力は同じ結果になる

#### `Session.handle`（関数）

コマンドから事実を決める純粋関数。副作用を持たず、同じ入力から同じ結果を返すので、試験が速い

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Session.scala)

#### `simulateWeek`（関数）

週次計算の純粋関数。4 役割の状態と発注量から、結果と次週の状態を返す。時刻・乱数・永続化を知らない

場所: [`apps/beer-game-scala/domain/src/main/scala/bgs/domain/Simulation.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/domain/src/main/scala/bgs/domain/Simulation.scala)

### 境界

核と副作用の層の間の約束。副作用を関数の束に閉じ込め、テストでは同じ型の関数に差し替える

#### `EventStore`（型）

イベントストアの約束。読む関数と、期待する版つきで追記する関数の束。同じ版への同時の追記は競合として返す（楽観的並行制御）

場所: [`apps/beer-game-scala/application/src/main/scala/bgs/application/Ports.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/application/src/main/scala/bgs/application/Ports.scala)

#### `Ports`（型）

核と永続化のつなぎ目。副作用を関数の束（ポート）に閉じ込めるので、コマンドの手順は、データベースなしで試せる

場所: [`apps/beer-game-scala/application/src/main/scala/bgs/application/Application.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/application/src/main/scala/bgs/application/Application.scala)

### 組み立て

本物の実装を束ねて、アプリケーションを起動する唯一の場所。他の層は、ここを知らない

#### `Wiring`（型）

本物の実装（データベース・ストア・ログ）を束ねて、アプリケーションを起動する唯一の場所。他の層は、ここを知らない

場所: [`apps/beer-game-scala/app/src/main/scala/bgs/app/Wiring.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/app/src/main/scala/bgs/app/Wiring.scala)

### 副作用

HTTP・データベースなどの外界との接点。薄く保ち、規則は核へ寄せる

#### `DoobieEventStore`（型）

イベントストアの実装。追記専用で、同じ版への同時の追記は一意制約の違反で検出して、一方だけを成功させる（楽観的並行制御）

場所: [`apps/beer-game-scala/adapter-persistence/src/main/scala/bgs/adapter/persistence/DoobieEventStore.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/adapter-persistence/src/main/scala/bgs/adapter/persistence/DoobieEventStore.scala)

#### `Routes`（型）

HTTP の入口。ハンドラーは薄く、入力の形の検証・認証の結果の受け渡し・応答の組み立てだけを行い、業務の規則は核に任せる

場所: [`apps/beer-game-scala/adapter-http/src/main/scala/bgs/adapter/http/Routes.scala`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-scala/adapter-http/src/main/scala/bgs/adapter/http/Routes.scala)
