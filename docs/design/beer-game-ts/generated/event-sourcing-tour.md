---
type: Design
title: "ガイドツアー（生成）: イベントソーシング（監査の記録としての事実）"
description: "事実（イベント）を決め、残し、状態を取り戻すまでの流れを、注釈 @guidedTour から動的に選び出し、順序の順に案内する。beer-game-ts は完全なイベントソーシングを採らないので、事実が監査の記録であり、状態は集約の行から読み戻す点を示す。手で編集しない。"
tags: [design, living-documentation, generated]
status: draft
generated: { by: "script:apps/beer-game-ts/scripts/guided-tour.ts (event-sourcing)", at: 2026-12-24T09:21:00.459Z }
---
# ガイドツアー（生成）: イベントソーシング（監査の記録としての事実）

> **自動生成**: このファイルは `npm run docs:tour` で、コードの `@guidedTour` から生成しています。直接編集せず、コードのタグを直してください（CI が、コードとの一致を検査します）。

事実（イベント）を中心に、事実を決める → 事実を残す → 状態を取り戻すの順に案内する。

**beer-game-ts は、完全なイベントソーシングを採らない**（[アーキテクチャ設計](../architecture-backend.md)）。事実は追記専用の監査の記録で、現在の状態は事実の再生ではなく、集約の行から読み戻す。このツアーは、beer-game-kotlin・beer-game-rust の同名のツアー（事実が状態の正本）と、その違いを見比べるための案内でもある。

（7 ステップ）ステップは、タグ `@guidedTour` を付けた宣言を、ソースの走査で集めて、順序の順に並べたもの（名前や場所は名指ししない）。

## 全体の流れ

図の矢印は、読む順序を示す（実行時の呼び出しの順とは限らない）。

```plantuml
@startuml
left to right direction
package "事実を決める" {
  rectangle "1. saveDecision" as S1
  rectangle "2. SessionEvent" as S2
}
package "事実を残す" {
  rectangle "3. saveDecision" as S3
  rectangle "4. EventLog" as S4
  rectangle "5. PgEvents" as S5
}
package "状態を取り戻す" {
  rectangle "6. loadSession" as S6
  rectangle "7. PgSessions" as S7
}
S1 --> S2
S2 --> S3
S3 --> S4
S4 --> S5
S5 --> S6
S6 --> S7
@enduml
```

### 事実を決める

#### 1. `saveDecision`（関数）

規則を判断して、起きた事実（`DecisionSaved` など）を決める。集約は書き換えず、新しい集約と事実の組を返す。

場所: [`apps/beer-game-ts/src/domain/session.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/session.ts)

#### 2. `SessionEvent`（型）

進行で起きた事実の一覧（過去形）。現在の状態の正本ではなく、操作者と入力値を残す監査の記録として追記される。状態は集約の行から読み戻す（完全なイベントソーシングはしない）。

場所: [`apps/beer-game-ts/src/domain/session.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/session.ts)

### 事実を残す

#### 3. `saveDecision`（メソッド）

判断で得た集約の保存と、事実の追記を、同じトランザクションで行う。事実だけを残して集約を残さない、あるいはその逆は、起きない。

場所: [`apps/beer-game-ts/src/application/index.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/application/index.ts)

#### 4. `EventLog`（型）

事実の追記の約束（ポート）。`append` だけで、更新も削除も無い。外側の実装（メモリ版・PostgreSQL 版）を差し替えられる。

場所: [`apps/beer-game-ts/src/ports/index.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/ports/index.ts)

#### 5. `PgEvents`（クラス）

事実を events に、種類と JSON の本体で追記する。書き換えず、消さない（保持の期限後の連鎖削除を除く）。

場所: [`apps/beer-game-ts/src/adapters/persistence/pg-repositories.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/persistence/pg-repositories.ts)

### 状態を取り戻す

#### 6. `loadSession`（関数）

現在の状態は、事実の再生ではなく、集約の行（週・役割別の状態・意思決定・履歴）をそのまま読み戻して得る。事実は、状態の復元には使わない。

場所: [`apps/beer-game-ts/src/application/index.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/application/index.ts)

#### 7. `PgSessions`（クラス）

集約の行から、状態を読み戻す。楽観的な版の一致で更新するので、同時の更新のうち片方だけが通る。

場所: [`apps/beer-game-ts/src/adapters/persistence/pg-repositories.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/persistence/pg-repositories.ts)
