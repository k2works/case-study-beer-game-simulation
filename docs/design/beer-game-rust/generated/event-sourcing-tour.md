---
type: Design
title: "ガイドツアー（生成）: イベントソーシング"
description: "事実（イベント）を決め、残し、状態を取り戻すまでの流れを、注釈 @tour から動的に選び出し、順位の順に案内する。状態の正本が事実の列であることを追う開発者の入口になる。手で編集しない。"
tags: [design, generated]
status: draft
generated: { by: beergame-livingdoc }
---

# ガイドツアー（生成）: イベントソーシング

この文書は、コードの注釈とソースから生成した。手で編集しない（試験 `livingdoc` が、コードとの差で失敗する）。再生成: `just livingdoc`（`cargo run -q -p beergame-livingdoc -- generate`）。

事実（イベント）を中心に、事実を決める → 事実を残す → 状態を取り戻すの順に案内する。（9 ステップ）
ステップは、注釈 `@tour` を付けた要素を、ソースの走査で集めて、順位（rank）の順に並べたもの（名前や場所は名指ししない）。
各ステップの説明は、注釈の説明から取り出す。コマンドとイベントの対応は[イベント一覧](./events.md)を参照する。

## 全体の流れ

図の矢印は、読む順序を示す（実行時の呼び出しの順とは限らない。たとえば、問い合わせ側は投影を読むだけで、書き込みの後続ではない）。

```plantuml
@startuml
left to right direction
package "事実を決める" {
  rectangle "1. decide_session" as S1
  rectangle "2. SessionEvent" as S2
}
package "事実を残す" {
  rectangle "3. EventStore" as S3
  rectangle "4. PgEventStore" as S4
  rectangle "5. SessionCodec" as S5
  rectangle "6. upcast" as S6
}
package "状態を取り戻す" {
  rectangle "7. replay_session" as S7
  rectangle "8. evolve_session" as S8
  rectangle "9. rebuild_in" as S9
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

### 事実を決める

#### 1. `decide_session`（関数）

規則を判断して、起きた事実（イベント）を決める。状態は書き換えず、事実だけを返す

場所: [`apps/beer-game-rust/crates/domain/src/session.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/domain/src/session.rs)

#### 2. `SessionEvent`（型）

進行で起きた事実の一覧。過去形の名前で、起きたことだけを表す。状態の正本はこの事実の列で、現在の状態はここから畳み込んで得る

場所: [`apps/beer-game-rust/crates/domain/src/session.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/domain/src/session.rs)

### 事実を残す

#### 3. `EventStore`（トレイト）

事実の追記の約束（ポート）。読む（事実の列と版）と、期待する版を添えて追記するだけで、更新と削除は無い。外側の実装を差し替えられる

場所: [`apps/beer-game-rust/crates/application/src/lib.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/application/src/lib.rs)

#### 4. `PgEventStore`（型）

事実を追記専用で残す実装。書き換えず消さず、同じ版への同時の追記は一意制約の違反で検出して片方だけを成功させる

場所: [`apps/beer-game-rust/crates/adapter-persistence/src/store.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/adapter-persistence/src/store.rs)

#### 5. `SessionCodec`（型）

事実と保存の形（種類・版・JSON のペイロード）の相互の変換。追記するときは `encode`、読むときは `decode` と、投影の文の導出がここにある

場所: [`apps/beer-game-rust/crates/adapter-persistence/src/codec.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/adapter-persistence/src/codec.rs)

#### 6. `upcast`（関数）

古い版で残した事実を、読むときに現行の形へ変換する。残した事実は書き換えず、形の変更は版と変換の列で吸収する

場所: [`apps/beer-game-rust/crates/adapter-persistence/src/upcast.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/adapter-persistence/src/upcast.rs)

### 状態を取り戻す

#### 7. `replay_session`（関数）

事実の列を最初から畳み込んで、現在の状態を取り戻す。状態を保存せずに、いつでも再現できる。採用できなかった事実の位置も返す

場所: [`apps/beer-game-rust/crates/domain/src/session.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/domain/src/session.rs)

#### 8. `evolve_session`（関数）

1 つの事実を状態に採用する純粋関数。規則を持たず、確定済みの結果をそのまま採用する。再生しても、追記したときと同じ状態になる

場所: [`apps/beer-game-rust/crates/domain/src/session.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/domain/src/session.rs)

#### 9. `rebuild_in`（関数）

投影が壊れたら、残した事実を最初から読み直して、同じ文で投影を作り直す。事実が正本なので、読み取りモデルはいつでも再構築できる

場所: [`apps/beer-game-rust/crates/adapter-persistence/src/maintenance.rs`](https://github.com/k2works/case-study-beer-game-simulation/blob/develop/apps/beer-game-rust/crates/adapter-persistence/src/maintenance.rs)
