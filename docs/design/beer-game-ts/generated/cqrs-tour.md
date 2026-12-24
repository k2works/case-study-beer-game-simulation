---
type: Design
title: "ガイドツアー（生成）: CQRS"
description: "コマンド側・保存と読み取りモデル・問い合わせ側の流れを、注釈 @guidedTour から動的に選び出し、順序の順に案内する。処理の流れを追いたい開発者が、順に読む入口になる。手で編集しない。"
tags: [design, living-documentation, generated]
status: draft
generated: { by: "script:apps/beer-game-ts/scripts/guided-tour.ts (cqrs)", at: 2026-12-24T09:20:45.470Z }
---
# ガイドツアー（生成）: CQRS

> **自動生成**: このファイルは `npm run docs:tour` で、コードの `@guidedTour` から生成しています。直接編集せず、コードのタグを直してください（CI が、コードとの一致を検査します）。

処理の流れを、コマンド側 → 保存と読み取りモデル → 問い合わせ側の順に案内する。

beer-game-ts の読み取りは、**イベントから投影を作る形ではなく**、確定のときに役割別の週結果を行として書き、問い合わせはその行を SQL で読む（[ADR-005](../../../adr/beer-game-ts/005-role-results-and-sql-read-models.md)）。

（9 ステップ）ステップは、タグ `@guidedTour` を付けた宣言を、ソースの走査で集めて、順序の順に並べたもの（名前や場所は名指ししない）。

## 全体の流れ

図の矢印は、読む順序を示す（実行時の呼び出しの順とは限らない）。

```plantuml
@startuml
left to right direction
package "コマンド側" {
  rectangle "1. registerApiV1Commands" as S1
  rectangle "2. saveDecision" as S2
  rectangle "3. saveDecision" as S3
}
package "保存と読み取りモデル" {
  rectangle "4. PgUnitOfWork" as S4
  rectangle "5. PgSessions" as S5
  rectangle "6. PgEvents" as S6
}
package "問い合わせ側" {
  rectangle "7. registerApiV1Reads" as S7
  rectangle "8. getReview" as S8
  rectangle "9. PgReviewReader" as S9
}
S1 --> S2
S2 --> S3
S3 --> S4
S4 --> S5
S5 --> S6
S6 --> S7
S7 --> S8
S8 --> S9
@enduml
```

### コマンド側

#### 1. `registerApiV1Commands`（関数）

コマンドの入口。参加者が発注を保存する要求（`PUT /api/v1/sessions/{sessionId}/decisions`）を、入力を検証したコマンドに変える。返すのは状態ではなく版だけで、読み取りは別の経路（問い合わせ側）が受け持つ。

場所: [`apps/beer-game-ts/src/adapters/http/routes-v1-commands.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/http/routes-v1-commands.ts)

#### 2. `saveDecision`（メソッド）

コマンドの共通の流れ。認証して集約を読み、規則（ドメイン）に判断させ、保存と事実の追記を同じトランザクションで行う。共同入力の競合は、最新の値と保存者を添えて返す。

場所: [`apps/beer-game-ts/src/application/index.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/application/index.ts)

#### 3. `saveDecision`（関数）

進行の規則（入力の保存）を判断し、新しい集約と事実（イベント）を返す。引数の集約を書き換えず、時刻も DB も知らない。返した集約と事実が、次に保存される。

場所: [`apps/beer-game-ts/src/domain/session.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/session.ts)

### 保存と読み取りモデル

#### 4. `PgUnitOfWork`（クラス）

書き込みのトランザクション。集約の保存と、役割別の週結果の行（読み取りモデル）の書き込み、事実の追記を、同じトランザクションで行う。成功したら全部、失敗したら何も残らないので、読み取り側が書きかけを読むことはない。

場所: [`apps/beer-game-ts/src/adapters/persistence/pg-unit-of-work.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/persistence/pg-unit-of-work.ts)

#### 5. `PgSessions`（クラス）

集約の保存。週が確定したときは、役割別の週結果を行として書く（読み取りモデル）。振り返り・観察・出力は、この行を SQL で読み、イベントから作り直さない。

場所: [`apps/beer-game-ts/src/adapters/persistence/pg-repositories.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/persistence/pg-repositories.ts)

#### 6. `PgEvents`（クラス）

事実（イベント）の追記。操作者と入力値を残す監査の記録で、読み取りの元ではない（読み取りは週結果の行を読む）。

場所: [`apps/beer-game-ts/src/adapters/persistence/pg-repositories.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/persistence/pg-repositories.ts)

### 問い合わせ側

#### 7. `registerApiV1Reads`（関数）

問い合わせの入口。コマンドとは別の経路で、資格を確かめてユースケースの読み取りを呼ぶだけ。状態は変えず、見せる範囲（呼び出した人の役割）の絞り込みはユースケースが行う。

場所: [`apps/beer-game-ts/src/adapters/http/routes-v1-reads.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/http/routes-v1-reads.ts)

#### 8. `getReview`（メソッド）

振り返りの問い合わせ。書き込みのモデル（集約）を経由せず、開示してよいか（終了後だけ）を判定してから、読み取り専用の経路で役割別の週結果を読む。コマンドの経路とは別。

場所: [`apps/beer-game-ts/src/application/index.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/application/index.ts)

#### 9. `PgReviewReader`（クラス）

週結果の表を、読み取り専用で SQL で読む。ロックを取らず、イベントを再生せず、集約も経由しない。書き込みのモデルとは別の形（役割別の行）で持つ。

場所: [`apps/beer-game-ts/src/adapters/persistence/pg-review-reader.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/persistence/pg-review-reader.ts)
