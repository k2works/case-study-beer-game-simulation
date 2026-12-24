---
type: Design
title: "サイトシーイング・マップ（生成）: DDD"
description: "ドメイン駆動設計（戦略的設計と戦術的設計）の見どころを、注釈 @landmark から動的に選び出し、順序なしで区分ごとに示す。まず見るべき場所の地図。手で編集しない。"
tags: [design, living-documentation, generated]
status: draft
generated: { by: "script:apps/beer-game-ts/scripts/guided-tour.ts (ddd-map)", at: 2026-12-24T09:21:00.462Z }
---
# サイトシーイング・マップ（生成）: DDD

> **自動生成**: このファイルは `npm run docs:tour` で、コードの `@landmark` から生成しています。直接編集せず、コードのタグを直してください（CI が、コードとの一致を検査します）。

このアプリケーションの設計は、**戦略的設計（言葉と、力を注ぐ場所）と、戦術的設計（モデルの部品）**で読む。まず見るべき場所を絞って示す。

見どころは、タグ `@landmark` を付けた宣言を、ソースの走査で集めたもの（名前や場所は名指ししない）。順序は付けない（処理の流れを順にたどるには、ガイドツアーを使う）。

## 全体の構成

見どころを、区分ごとの枠に並べる（順序は付けない。枠の間に矢印は引かない）。

```plantuml
@startuml
left to right direction
package "戦略的設計" {
  [observe] as L1
  [canDisclose] as L2
  [simulateWeek] as L3
}
package "戦術的設計" {
  [Game] as L4
  [Session] as L5
}
@enduml
```

### 戦略的設計

業務の言葉をそろえ、力を注ぐ場所（中核）を決める。何を作り込み、何を割り切るかの判断

#### `observe`（関数）

観察者への開示の判定。役割別の値と需要を出さず、合計は寄与者が 2 役割以上のときだけ出す。参加者には開かせない（自分の値から相手の値を逆算できるため）。

場所: [`apps/beer-game-ts/src/domain/observation.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/observation.ts)

#### `canDisclose`（関数）

情報の制約の要。振り返りを開示してよいかの判定が、この 1 か所に集まっている（終了後だけ）。他の経路から漏れないよう、判定を散らさない。

場所: [`apps/beer-game-ts/src/domain/review.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/review.ts)

#### `simulateWeek`（関数）

ゲームのルールの核。週次の計算（入荷 → 受注 → 出荷 → 在庫・受注残 → 発注 → 遅延の前進 → 費用）が、純粋関数 1 つに閉じている。ここが分かれば、画面の数字の意味が分かる。

場所: [`apps/beer-game-ts/src/domain/simulate-week.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/simulate-week.ts)

### 戦術的設計

モデルの部品。集約が不変条件を守り、操作は新しい集約と事実（イベント）を返す

#### `Game`（型）

準備の集約。設定・参加者・役割の割り当てと、開始の条件（4 役割がそろう）を持つ。不変で、操作は新しい Game とイベントを返す。

場所: [`apps/beer-game-ts/src/domain/game.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/game.ts)

#### `Session`（型）

進行の集約。週・役割別の状態・発注・履歴を持ち、確定と自動確定の不変条件を守る。Game とは別の集約にして、更新の競合を小さくしている。

場所: [`apps/beer-game-ts/src/domain/session.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/session.ts)
