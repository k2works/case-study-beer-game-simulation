---
type: Design
title: "ガイドツアー（生成）: CQRS"
description: "コマンド側・イベントと投影・問い合わせ側の流れを、注釈 @tour から動的に選び出し、順位の順に案内する。処理の流れを追いたい開発者が、順に読む入口になる。手で編集しない。"
tags: [design, generated]
status: draft
generated: { by: beergame-livingdoc }
---

# ガイドツアー（生成）: CQRS

この文書は、コードの注釈とソースから生成した。手で編集しない（試験 `livingdoc` が、コードとの差で失敗する）。再生成: `just livingdoc`（`cargo run -q -p beergame-livingdoc -- generate`）。

処理の流れを、コマンド側 → イベントと投影 → 問い合わせ側の順に案内する。（9 ステップ）
ステップは、注釈 `@tour` を付けた要素を、ソースの走査で集めて、順位（rank）の順に並べたもの（名前や場所は名指ししない）。
各ステップの説明は、注釈の説明から取り出す。コマンドとイベントの対応は[イベント一覧](./events.md)を参照する。

## 全体の流れ

図の矢印は、読む順序を示す（実行時の呼び出しの順とは限らない。たとえば、問い合わせ側は投影を読むだけで、書き込みの後続ではない）。

```plantuml
@startuml
left to right direction
package "コマンド側" {
  rectangle "1. decide" as S1
  rectangle "2. execute_decision" as S2
  rectangle "3. decide_session" as S3
}
package "イベントと投影" {
  rectangle "4. PgEventStore" as S4
  rectangle "5. session_statements" as S5
  rectangle "6. run_statement" as S6
}
package "問い合わせ側" {
  rectangle "7. session_state" as S7
  rectangle "8. session_snapshot" as S8
  rectangle "9. session_view" as S9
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

#### 1. `decide`（関数）

コマンドの入口。HTTP の要求を、入力を検証したコマンドに変え、状態ではなく版だけを返す。認証と冪等のキーを添えて、共通の実行手順へ渡す

場所: [`apps/beer-game-rust/crates/adapter-http/src/api.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/adapter-http/src/api.rs)

#### 2. `execute_decision`（関数）

コマンドの共通の手順。読む → 決める → 追記する → 確定するを 1 つのトランザクションで行い、競合したときは新しいトランザクションで読み直して決め直す

場所: [`apps/beer-game-rust/crates/application/src/lib.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/application/src/lib.rs)

#### 3. `decide_session`（関数）

進行の規則を判断し、事実（イベント）の列か誤りを返す純粋関数。状態を変えず、副作用も無い。返した事実が、次に追記される

場所: [`apps/beer-game-rust/crates/domain/src/session.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/domain/src/session.rs)

### イベントと投影

#### 4. `PgEventStore`（型）

事実を events に追記する。ストリームごとの版の一意制約で、同時の更新のうち片方だけを通す。追記した事実が、投影の元になる

場所: [`apps/beer-game-rust/crates/adapter-persistence/src/store.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/adapter-persistence/src/store.rs)

#### 5. `session_statements`（関数）

事実から、読み取りモデルの行の変更（SQL と束縛値）を導く純粋な関数。問い合わせの形に合わせて、役割別の値と合計などを別の表に分ける

場所: [`apps/beer-game-rust/crates/adapter-persistence/src/projection.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/adapter-persistence/src/projection.rs)

#### 6. `run_statement`（関数）

導いた行の変更を、追記と同じトランザクションで書く（同期投影）。追記と投影が一緒に確定するので、読み取りが古い表示を返すことが無い

場所: [`apps/beer-game-rust/crates/adapter-persistence/src/store.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/adapter-persistence/src/store.rs)

### 問い合わせ側

#### 7. `session_state`（関数）

問い合わせの入口。コマンドとは別の経路で、認証して投影を読み、イベントを再生しない。呼び出した人ごとに見せる範囲を絞って返す

場所: [`apps/beer-game-rust/crates/adapter-http/src/api.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/adapter-http/src/api.rs)

#### 8. `session_snapshot`（関数）

投影の表を読み取りで読む。行と同じ時点の版を返し、イベントは再生しない。書き込みのモデルとは別の形（問い合わせ向け）で持つ

場所: [`apps/beer-game-rust/crates/app/src/lib.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/app/src/lib.rs)

#### 9. `session_view`（関数）

読んだ行に、呼び出した人ごとの開示の規則を掛けて応答の形にする。他の役割の値は返さない

場所: [`apps/beer-game-rust/crates/adapter-http/src/views.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/adapter-http/src/views.rs)
