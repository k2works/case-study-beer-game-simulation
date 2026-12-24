---
type: Design
title: "ガイドツアー（生成）: ウォーキングスケルトン"
description: "発注の保存から 1 週が確定するまでの縦の流れ（入口 → ユースケース → ドメイン → 永続化）を、注釈 @guidedTour から動的に選び出し、順序の順に案内する。手で編集しない。"
tags: [design, living-documentation, generated]
status: draft
generated: { by: "script:apps/beer-game-ts/scripts/guided-tour.ts (walking-skeleton)", at: 2026-12-24T09:21:00.456Z }
---
# ガイドツアー（生成）: ウォーキングスケルトン

> **自動生成**: このファイルは `npm run docs:tour` で、コードの `@guidedTour` から生成しています。直接編集せず、コードのタグを直してください（CI が、コードとの一致を検査します）。

最初の縦の切片（発注の保存 → 週の確定）を、入口 → ユースケース → ドメイン → 永続化の順に案内する。
初めてコードを読む人は、ここから始めて、各ステップのファイルを開いてください。

全体の構造は [バックエンドのアーキテクチャ](../architecture-backend.md)、層の依存の理由は [ADR-003](../../../adr/beer-game-ts/003-ports-and-adapters-with-lint.md) を参照してください。

（7 ステップ）ステップは、タグ `@guidedTour` を付けた宣言を、ソースの走査で集めて、順序の順に並べたもの（名前や場所は名指ししない）。

## 全体の流れ

図の矢印は、読む順序を示す（実行時の呼び出しの順とは限らない）。

```plantuml
@startuml
left to right direction
package "入口" {
  rectangle "1. registerApiV1Commands" as S1
  rectangle "2. buildServer" as S2
}
package "ユースケース" {
  rectangle "3. createApplication" as S3
}
package "ドメイン" {
  rectangle "4. saveDecision" as S4
  rectangle "5. commitWeek" as S5
  rectangle "6. simulateWeek" as S6
}
package "永続化" {
  rectangle "7. PgUnitOfWork" as S7
}
S1 --> S2
S2 --> S3
S3 --> S4
S4 --> S5
S5 --> S6
S6 --> S7
@enduml
```

### 入口

#### 1. `registerApiV1Commands`（関数）

参加者が発注を保存する要求（`PUT /api/v1/sessions/{sessionId}/decisions`）。入力する役割は資格から決まり、意思決定の版は `If-Match` で送る（他の操作で更新されていたら、黙って上書きしないため）。画面は Kotlin 版・Rust 版と共通の `apps/beer-game-web` で、HTTP の契約（`apps/beer-game-contracts/openapi.yaml`）だけを話す。次は、サーバー側の入口。

場所: [`apps/beer-game-ts/src/adapters/http/routes-v1-commands.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/http/routes-v1-commands.ts)

#### 2. `buildServer`（関数）

HTTP の入口。Origin の検査、Cookie から資格の選択、zod による入力の検証、エラーの Problem JSON への変換を行う。**ルールは持たず**、ユースケースを呼ぶだけ。次は、ユースケース。

場所: [`apps/beer-game-ts/src/adapters/http/server.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/http/server.ts)

### ユースケース

#### 3. `createApplication`（関数）

1 回の操作を `UnitOfWork`（1 つのトランザクション）の中で行い、資格を確認し、集約を呼び、保存する。**ルールはここに書かない**（層の依存は lint で守られる）。次は、集約のルール。

場所: [`apps/beer-game-ts/src/application/index.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/application/index.ts)

### ドメイン

#### 4. `saveDecision`（関数）

ルールの本体その 1。担当の役割だけが、進行中に、範囲内の数量を、版が一致するときだけ保存できる。自動確定のゲームでは、最後の保存で、同じ操作の中で週を確定する。

場所: [`apps/beer-game-ts/src/domain/session.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/session.ts)

#### 5. `commitWeek`（関数）

ルールの本体その 2。進行役だけが、4 役割の発注がそろい、週と版が一致するときだけ確定できる（確認した後に入力が変わったら拒否）。計算は `simulateWeek` に任せ、役割別の週結果を履歴に積む。

場所: [`apps/beer-game-ts/src/domain/session.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/session.ts)

#### 6. `simulateWeek`（関数）

週次の計算（純粋関数）。入荷 → 受注 → 出荷 → 在庫・受注残 → 発注 → 遅延の前進 → 費用の順。時刻・DB・認可に依存しない。golden とプロパティテストで守られている。次は、結果の保存。

場所: [`apps/beer-game-ts/src/domain/simulate-week.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/domain/simulate-week.ts)

### 永続化

#### 7. `PgUnitOfWork`（クラス）

トランザクションの境界。1 回の操作の保存（集約、役割別の週結果、イベント、冪等記録）は、すべて成功するか、何も残らない。版つきの更新で、同時の更新も検出する。保存のたびに `pg_notify` され（`PgNotifier`。受信が生きているかは `/api/v1/ready` の `notifier` で確かめる）、画面は応答の `versions` に追いつくまで状態を取得し直して更新される。動く様子は、共有の画面の受け入れ（`apps/beer-game-web` の `@ui`。TS 版のバックエンドで CI が実行する）で確認できる。

場所: [`apps/beer-game-ts/src/adapters/persistence/pg-unit-of-work.ts`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-ts/src/adapters/persistence/pg-unit-of-work.ts)
