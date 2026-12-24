---
type: Design
title: "サイトシーイング・マップ（生成）: アプリケーションアーキテクチャ"
description: "アプリケーションの構造（核の純粋関数と、外側の薄い副作用の層）の見どころを、注釈 @landmark から動的に選び出し、順序なしで層ごとに示す。まず見るべき場所の地図。手で編集しない。"
tags: [design, living-documentation, generated]
status: draft
generated: { by: "script:apps/beer-game-ts/scripts/guided-tour.ts (architecture-map)", at: 2026-12-24T09:20:45.474Z }
---
# サイトシーイング・マップ（生成）: アプリケーションアーキテクチャ

> **自動生成**: このファイルは `npm run docs:tour` で、コードの `@landmark` から生成しています。直接編集せず、コードのタグを直してください（CI が、コードとの一致を検査します）。

このアプリケーションの構造は、**核の純粋関数と、外側の薄い副作用の層**（ポートとアダプター）。まず見るべき場所を、層ごとに示す。

見どころは、タグ `@landmark` を付けた宣言を、ソースの走査で集めたもの（名前や場所は名指ししない）。順序は付けない（処理の流れを順にたどるには、ガイドツアーを使う）。

## 全体の構成

見どころを、区分ごとの枠に並べる（順序は付けない。枠の間に矢印は引かない）。

```plantuml
@startuml
left to right direction
package "核" {
  [saveDecision] as L1
  [simulateWeek] as L2
}
package "境界" {
  [createApplication] as L3
  [UnitOfWork] as L4
}
package "組み立て" {
  [composeApplication] as L5
}
package "副作用" {
  [buildServer] as L6
  [PgUnitOfWork] as L7
}
@enduml
```

### 層の間の依存の向き

ソースの import から導いた、層の依存（`src/` の直下のディレクトリ）。内側は、外側を知らない。

- `domain` は、どの層にも依存しない
- `ports` は `domain` に依存する
- `application` は `domain`、`ports` に依存する
- `adapters` は `domain`、`ports`、`application` に依存する
- `config` は、どの層にも依存しない

### 核

副作用を持たない純粋な規則。入力から結果を決める。テストが速く、同じ入力は同じ結果になる

#### `saveDecision`（関数）

進行の規則。入力の保存・週の確定などを、集約と引数から結果を決める純粋な関数に集める。外側の層は、これを呼んで保存するだけ。

場所: [`apps/beer-game-ts/src/domain/session.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/session.ts)

#### `simulateWeek`（関数）

副作用の無い計算。時刻・DB・乱数に依存しない純粋関数なので、テストが速く、同じ入力は同じ結果になる。

場所: [`apps/beer-game-ts/src/domain/simulate-week.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/simulate-week.ts)

### 境界

核と副作用の層の間の約束。ユースケースが、トランザクション境界（UnitOfWork）を通して外側を呼ぶ

#### `createApplication`（関数）

ユースケース層の入口。1 回の操作は 1 つのトランザクション。ルールを持たず、認証 → 集約の呼び出し → 保存の順に進めるだけ。

場所: [`apps/beer-game-ts/src/application/index.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/application/index.ts)

#### `UnitOfWork`（型）

トランザクション境界の契約。成功したら全部、失敗したら何も残らない。メモリ版と PostgreSQL 版の 2 つの実装が、同じ契約でテストされている。

場所: [`apps/beer-game-ts/src/ports/index.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/ports/index.ts)

### 組み立て

本物の実装を束ねて、アプリケーションを起動する唯一の場所。他の層は、ここを知らない

#### `composeApplication`（関数）

本物の実装（PostgreSQL・HMAC の資格・計測）を束ねて、ユースケースの境界を満たす唯一の場所。他の層は、ここを知らない。

場所: [`apps/beer-game-ts/src/compose.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/compose.ts)

### 副作用

HTTP・データベースなどの外界との接点。薄く保ち、規則は核へ寄せる

#### `buildServer`（関数）

HTTP の入口。Origin の検査、資格の選択、入力の検証、エラーの変換を、ここでまとめて行う。ルールは持たない。

場所: [`apps/beer-game-ts/src/adapters/http/server.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/http/server.ts)

#### `PgUnitOfWork`（クラス）

永続化の入口。ユースケースが決めた保存を、1 つのトランザクションで PostgreSQL に書く。ルールは持たない。

場所: [`apps/beer-game-ts/src/adapters/persistence/pg-unit-of-work.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/persistence/pg-unit-of-work.ts)
