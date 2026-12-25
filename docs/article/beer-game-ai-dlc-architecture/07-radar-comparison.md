---
type: Article
title: "7. レーダーチャートによる比較調査"
description: "classic と ai-dlc-v2 を 8 つの軸で採点し、レーダーチャートで比べる。点は著者の判断で、根拠は 1〜6 章の実測と実コードで示す。"
tags: [article, architecture]
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-12-24T12:00:00Z }
---

# 7. レーダーチャートによる比較調査

1〜6 章で、`apps/beer-game-ai-dlc-classic`（以下 classic）と `apps/beer-game-ai-dlc-v2`（以下 v2）を、構成・集約・永続化・検証・判断の記録から比べました。この章では、その結果を **8 つの軸**にまとめ、レーダーチャートで並べます。

**参考として、`apps/beer-game-ts`（以下 ts。設計書での呼び名は v2）も加えます。** 1 章で述べたとおり、ts は classic から v2 への系譜の途中にあり、v2 は ts を設計の参考にしました。本文の比較は classic と v2 が中心で、ts は「間に何があったか」を見るための、参考の系列です。

ts には画面（`src/ui`、`src/web` に当たる部分）がありません。画面は別の契約と構成で扱われます（ts の ADR-014）。そのため、規模を比べるときは、サーバー側だけで比べます。

> **採点は著者の判断です。** 測定値ではありません。各点の根拠は、下の表と、1〜6 章の実測・実コードに示します。別の人が採点すれば、点は変わります。

## 8 つの軸

| 軸 | 見ているもの | 高い点の条件 | 根拠の章 |
| :--- | :--- | :--- | :---: |
| 責務の分離 | 集約と計算が分かれているか | 計算が、状態を持たない純粋関数として独立している | 3 |
| 層の依存の機械的検査 | 依存の向きを、道具が守るか | lint と試験で、違反が CI で落ちる | 2、5 |
| 保存の差し替えやすさ | 保存先を取り替えられるか | 保存の口がインターフェースで、実装が複数ある | 2、4 |
| 検証の厚み | 試験と CI が厚いか | 試験の数、e2e、負荷、アクセシビリティ、golden test | 5 |
| 運用の単純さ | 外部の構成要素と、運用の機構が少ないか | 保持・削除・通知が、少ない部品で動く | 4 |
| 判断の先行度 | 設計の判断が、実装より先に書かれたか | 設計の記録が、実装の前にある | 6 |
| 規模の小ささ | 読む量が少ないか | コードの行数とファイル数が少ない | 1 |
| 更新の即時性 | 画面が、変化をすぐ知るか | サーバーからの通知で、待たずに更新される | 4 |

後ろの 2 軸（規模の小ささ、更新の即時性）は、**classic が有利になる軸**として、わざと入れています。v2 の得点だけが高くなる軸ばかりでは、比較になりません。

## ts の実測

ts は、1 章と同じコマンドで数えました（`apps/beer-game-ts` で実行）。

```bash
find src -type f | wc -l                  # 38
find src -type f | xargs cat | wc -l      # 7,581
find tests -type f \( -name '*.test.ts' -o -name '*.test.tsx' -o -name '*.spec.ts' -o -name '*.spec.tsx' \) | wc -l   # 36
# 上の find の結果に it( / test( で始まる行を数える                                                                    # 548
```

| 指標 | classic | v2 | ts（参考） |
| :--- | ---: | ---: | ---: |
| `src` のファイル数 | 25 | 54 | 38 |
| `src` の行数 | 5,061 | 10,131 | 7,581 |
| うちサーバー側の行数 | 3,201 | 6,927 | 7,581（画面なし） |
| 試験ファイル数 | 27 | 84 | 36 |
| 試験の定義の数 | 189 | 838 | 548 |
| マイグレーションのファイル数 / 行数 | 5 / 174 | 5 / 283 | 10 / 340 |
| 判断の記録（ADR） | 8 | 6（Domain Design） | 14 |
| CI のジョブ（`beer-game-ts.yml`） | 1 | 7 | 5（`verify`・`e2e`・`container`・`infra`・`scripts`） |

ts はサーバー側だけで、v2 のサーバー側（6,927 行）より大きく、classic のサーバー側（3,201 行）の約 2.4 倍です。

## 点の根拠

点は 1〜5 です。ts の点は、参考の系列です。

| 軸 | classic | v2 | ts | 根拠 |
| :--- | :---: | :---: | :---: | :--- |
| 責務の分離 | 2 | 4 | 4 | classic は、`GameService` がメモリ上の `Game` を操作し、`simulateWeek` が週・状態・版を持つ。v2 は、`GameSession` が進行を所有し、`computeWeek` は入出力に週・状態・版を持たない。ts は、`saveDecision`・`simulateWeek` が集約を引数に取る純粋関数で、ゲームと進行の集約を分けている（ts の ADR-004） |
| 層の依存の機械的検査 | 1 | 4 | 4 | classic は検査なし。v2 は lint の `no-restricted-imports` と構造の試験。ts は、`eslint.config.js` の `no-restricted-imports` で、`domain`・`ports`・`application` の 3 層の逆向きの依存を禁じる（ts の ADR-003）。構造の試験は、確かめていない |
| 保存の差し替えやすさ | 1 | 4 | 3 | classic に差し替え口はない。v2 は `Store` と `GameTx` があり、PostgreSQL 版とメモリ版がある。ts は `SessionRepository`・`EventLog`・`UnitOfWork` のポートがあるが、`src` の実装は PostgreSQL 版（`PgSessions`・`PgEvents`・`PgUnitOfWork`）だけ |
| 検証の厚み | 2 | 5 | 4 | 試験ファイル 27・84・36、試験の定義 189・838・548。CI のジョブは 1・7・5。golden test は、v2 が独立した試験と別導出の検査を持ち、ts は `simulateWeek` の試験の中に golden の節（`describe('simulateWeek: golden（改訂版キット…』）`）を持つ。classic にはない |
| 運用の単純さ | 2 | 4 | 3 | classic の削除は SQS と所有者別ワーカーの Saga で、保持に関わる表が 8 表。v2 は外部キーの連鎖削除で、保持の表は 0 表。ts は連鎖削除（ts の ADR-007 が、キューを廃止）だが、`src/retention.ts` を EventBridge から 5 分ごとに起動する ECS タスクで動かすため、外部の構成要素が残る |
| 判断の先行度 | 2 | 4 | 3 | classic の ADR 8 本は、各 ADR が「実装済みの決定を事後に記録したもの」と述べる。v2 は、Domain Design の ADR 6 つが、実装の前に書かれた。ts の ADR 14 本は、作り直しの開始と並行して書かれた |
| 規模の小ささ | 4 | 2 | 2 | サーバー側の行数は、classic 3,201、v2 6,927、ts 7,581。ts は画面を含まない |
| 更新の即時性 | 4 | 3 | 4 | classic は SSE で版を通知する。v2 は画面が 1 秒間隔でポーリングする。ts は SSE で版だけを通知し（ts の ADR-006）、PostgreSQL の `LISTEN` / `NOTIFY`（`pg-notifier.ts`）で変化を拾い、SSE が切れたら 1 秒間隔のポーリングに切り替える設計 |

数え方は、1 章（規模）、5 章（試験と CI）、4 章（削除と通知）に、コマンドとともに載せています。ts の分は、この章の「ts の実測」に載せました。

## レーダーチャート

```mermaid
radar-beta
  title classic・v2・ts（参考）の比較（著者の採点）
  axis a1["責務の分離"], a2["層の依存の検査"], a3["保存の差し替え"], a4["検証の厚み"], a5["運用の単純さ"], a6["判断の先行度"], a7["規模の小ささ"], a8["更新の即時性"]
  curve classic["classic"]{2, 1, 1, 2, 2, 2, 4, 4}
  curve v2["ai-dlc-v2"]{4, 4, 4, 5, 4, 4, 2, 3}
  curve ts["beer-game-ts（参考）"]{4, 4, 3, 4, 3, 3, 2, 4}
  max 5
  min 0
  ticks 5
  showLegend true
```

## 実コードで、2 軸の根拠を確かめる

### 更新の即時性: SSE とポーリング

classic は、サーバーが接続を保持して、版の変化を押し出します（`apps/beer-game-ai-dlc-classic/src/api/app.ts`）。

```typescript
reply.hijack();
reply.raw.writeHead(200, {
  'content-type': 'text/event-stream',
  'cache-control': 'no-cache',
  connection: 'keep-alive',
});
const unsubscribe = gameRepository
  ? gameRepository.subscribeEvents(
      gameId,
      replay.at(-1)?.aggregateVersion ?? (await gameRepository.eventVersion(gameId, cursorId)),
      writeEvent,
    )
  : service.subscribeEvents(viewer, writeEvent);
```

v2 は、画面が一定の間隔で問い合わせます（`apps/beer-game-ai-dlc-v2/src/web/App.tsx`）。

```tsx
export function App({ api, storage, pollMs = 1000 }: Props) {
```

読みどころ:

- classic は、`text/event-stream` の接続を `hijack` して保持し、`subscribeEvents` に購読を登録します。**変化が起きたとき、すぐ**届きます。
- v2 は、既定が `pollMs = 1000` で、**最大約 1 秒**遅れます。引数 `pollMs` を外から渡せるので、試験では短くできます。
- 得るものと手放すもの: v2 のポーリングは、接続の保持と購読の管理が要らず、運用が単純になります。その代わり、即時性を手放します。**「運用の単純さ」と「更新の即時性」は、同じ選択の両面**です。

**ts（参考）** は、通知の口を、ポート `ChangeNotifier` として切り出しています（`apps/beer-game-ts/src/ports/index.ts`）。

```typescript
/** 状態の変化の通知（内容は含めず、変化があったことだけを伝える） */
export interface ChangeNotifier {
  subscribe(gameId: string, listener: () => void): () => void;
}
```

実装は PostgreSQL の `LISTEN` です（`src/adapters/persistence/pg-notifier.ts`）。

```typescript
client.on('notification', (msg) => {
  // …
});
// …
await client.query(`LISTEN ${CHANNEL}`);
```

読みどころ:

- 通知は「**変化があったことだけ**」を伝えます。内容は載せないので、受け取った側が改めて読みます。版だけを SSE で通知する ts の ADR-006 の設計です。
- 通知の口が、データベースの機能（`LISTEN` / `NOTIFY`）に乗っているので、アプリケーションが複数台でも、変化を拾えます。classic のメモリ上の購読（`subscribeEvents`）にはない利点です。
- 見逃しは、ポーリングで追いつく設計です（`pg-notifier.ts` のコメント）。classic の SSE と v2 のポーリングの、**中間の選択**になっています。

### 保存の差し替えやすさ: `Store` と `GameTx`

v2 の保存の口は、インターフェースです（`apps/beer-game-ai-dlc-v2/src/server/session/store.ts`）。

```typescript
export interface GameTx {
  readonly mutated: boolean;
  game(): GameRow;
  settings(): Promise<SettingsRow>;
  participants(): Promise<ParticipantRow[]>;
  // …
}

export interface Store {
  createGame(input: NewGame): Promise<void>;
  findCodeByHash(
    hashes: string[],
    kind: AccessCodeKind,
  ): Promise<{ gameId: string; kind: AccessCodeKind } | null>;
  findTokenByHash(hash: string): Promise<ResolvedToken | null>;
  // …
}
```

読みどころ:

- `GameTx` は、1 回の取引の中で使う読み書きの口です。`Store` は、取引の外の口（作成、コードや token の照合）です。**取引の内と外を、型で分けています**。
- `GameSession` は `Store` の上に作られ、PostgreSQL 版とメモリ版の 2 つの実装を取り替えられます。classic には、この差し替え口がありません。

**ts（参考）** も、保存の口をポートにしています（`apps/beer-game-ts/src/ports/index.ts`）。

```typescript
export interface UnitOfWork {
  run<T>(work: (repos: Repositories) => Promise<T>): Promise<T>;
}
```

読みどころ:

- v2 の `Store` と `GameTx` は、取引の内と外を別のインターフェースにしていました。ts の `UnitOfWork` は、`run` に渡した関数の中で、`Repositories`（`SessionRepository`、`EventLog` など）を使います。**取引の境界を、1 つの `run` で表す**形です。
- 実装は `PgUnitOfWork` と `PgSessions`・`PgEvents` で、`src` にあるのは PostgreSQL 版だけです。口はあるが、実装は 1 つ。保存の差し替えやすさを 3 点にしたのは、このためです。

### 層の依存の機械的検査: ts の `forbid`

ts は、ESLint の規則で層の逆向きの依存を禁じます（`apps/beer-game-ts/eslint.config.js`）。

```javascript
// 層の依存: domain → (なし) / ports → domain / application → domain, ports / adapters → 内側すべて
const forbid = (...names) => ({
  patterns: names.map((n) => ({
    group: [`**/${n}`, `**/${n}/**`],
    message: `この層から ${n} への依存は禁止です（ADR-003）。`,
  })),
});
```

読みどころ:

- 禁じる層の名前を並べるだけで、規則が組み立てられます。v2 の `no-restricted-imports` が、入口から `GameSession` への直接の import を禁じるのと同じ仕組みです。
- classic にはこの検査がありません。ts が先に導入し、v2 がそれを引き継いだ流れが、系譜から読めます。ただし、v2 が ts のこの規則を直接引き継いだかは、確かめていません。

## 軸の限界と、読み方

- **v2 が、すべての軸で勝つわけではありません。** 規模と即時性は classic が上です。v2 の点が高いのは、**検査と分離と記録の厚み**で、その分だけコードが増えています（10,131 行は 5,061 行の約 2 倍）。
- **数えにくいものは、含めていません。** 保守のしやすさ、学習の曲線、実行の速さ、セキュリティの強さは、この比較の外です。
- **実装の進み具合が混ざります。** v2 は classic の要件から作り直した後発で、検証と記録の厚みは、時間をかけた結果でもあります。後発であること自体が、点を押し上げています。
- **v2 の golden test は、Windows の開発機では 1 件失敗しました**（5 章）。原因は調べていません。CI は ubuntu で動くため、CI が落ちるとは言えませんが、「検証の厚み」の点は、この未確認を含んでいます。

## 結び

classic と v2 の差は、**後から足した仕組みの差**です。層の検査、保存の差し替え口、golden test、設計の記録の先行は、v2 が足したものです。一方、SSE の即時性と小さな規模は、足さなかったことの利点です。

レーダーチャートの形は、その選択を映します。v2 は広く厚く、classic は小さく速い。どちらが良いかは、**変更を楽に安全にできるか**（本プロジェクトの「よいソフトウェア」の定義）を、何に支払って得るかで決まります。

## 参考: ts は、2 つの間に立つ

レーダーチャートで ts の線は、classic と v2 の**間**に入ります。

| 軸 | classic | ts | v2 | ts の位置 |
| :--- | :---: | :---: | :---: | :--- |
| 責務の分離 | 2 | 4 | 4 | v2 と同じ。classic からの改善は、ts の時点で済んでいる |
| 層の依存の検査 | 1 | 4 | 4 | v2 と同じ。lint の導入は、ts が先 |
| 保存の差し替え | 1 | 3 | 4 | 口はあるが、実装は 1 つ |
| 検証の厚み | 2 | 4 | 5 | 間 |
| 運用の単純さ | 2 | 3 | 4 | 連鎖削除は採ったが、ECS タスクが残る |
| 判断の先行度 | 2 | 3 | 4 | 間 |
| 規模の小ささ | 4 | 2 | 2 | サーバーだけで、v2 のサーバーより大きい |
| 更新の即時性 | 4 | 4 | 3 | classic と同じ。通知の口が、データベースの機能に乗る |

読み取れること:

- **責務の分離と層の検査は、ts で済んでいます。** v2 は、この 2 軸で ts を超えていません。v2 の点が高い軸のうち、ts からさらに伸びたのは、保存の差し替え、検証の厚み、運用の単純さ、判断の先行度です。
- **更新の即時性は、v2 でだけ下がっています。** ts は SSE と `LISTEN` / `NOTIFY` を持ち、v2 は画面のポーリングにしました。運用の単純さを取り、即時性を手放した選択です。
- **ts は画面を持たないぶん、規模の比較が不利になります。** サーバー側だけで見ると、ts（7,581 行）は v2（6,927 行）より大きいです。v2 のサーバー側は、ts より約 650 行小さい値です。ただし、これは行数だけの話で、機能の量が同じとは限りません。

### 系譜の限界

- ts の点は、**ts の実コードと設計書から付けた**ものです。ts の試験を、この調査では実行していません。
- v2 が ts の設計をどこまで引き継いだかは、v2 の文書が ts を参照しているかを、すべては確かめていません（6 章）。上の表の「引き継ぎ」は、点の並びから読んだもので、v2 の記録で裏づけたものではありません。
