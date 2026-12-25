---
type: Article
title: "4. アーキテクチャ"
description: "層の依存の向きを、Gradle・Cargo・sbt のビルド定義と TypeScript の import から導く方法を比べる。"
tags: [article, living-documentation]
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-12-24T11:00:00Z }
---

# 4. アーキテクチャ

アーキテクチャのマップ（`architecture-sightseeing-map.md`）は、見どころを区分ごとの枠に並べ、**層の依存の向き**を添えます。この依存は、手で書いたものではなく、**ビルドの定義から導いたもの**です。

## 依存を導く元

| 言語 | 導く元 | 単位 |
| :--- | :--- | :--- |
| Kotlin | 各モジュールの `build.gradle.kts` | Gradle のモジュール |
| Rust | 各クレートの `Cargo.toml` | Cargo のクレート |
| Scala | `build.sbt` の `dependsOn` | sbt のプロジェクト |
| TypeScript | ソースの `import` | `src/` の直下のディレクトリ |

TypeScript だけが、ビルド定義に依存を持ちません。`apps/beer-game-ts` は 1 つのパッケージで、層はディレクトリです。そのため、生成器は `src/{domain,ports,application,adapters,config}` の `import` を読んで依存を導きます。

## 導かれた依存

Kotlin・Rust・Scala は、同じ 5 つの単位（`domain`・`application`・`adapter-persistence`・`adapter-http`・`app`）を持ちます。

| 単位 | Kotlin | Rust | Scala |
| :--- | :--- | :--- | :--- |
| `domain` | なし（最も内側） | なし | なし |
| `application` | `domain` | `domain` | `domain` |
| `adapter-persistence` | `application`、`domain` | `application`、`domain` | `application` |
| `adapter-http` | `application`、`domain` | `application`、`domain` | `application` |
| `app` | 4 つ全部 | 4 つ全部 | `adapter-http`、`adapter-persistence` |

Scala だけ、アダプターが `domain` を直接は宣言していません。`application` を通して、推移的に見えるためです。`build.sbt` の宣言を、そのまま写した結果です。

TypeScript の層は、次のとおりです。

| 層 | 依存 |
| :--- | :--- |
| `domain` | どの層にも依存しない |
| `ports` | `domain` |
| `application` | `domain`、`ports` |
| `adapters` | `domain`、`ports`、`application` |
| `config` | どの層にも依存しない |

TypeScript には、ポートの層（`ports`）が独立してあります。ほかの 3 言語では、ポートを `application` の中に持ちます。

## 層の構造（図）

Kotlin・Rust・Scala の 5 単位は、同じ形です。矢印は「依存する」の向きです。Scala のアダプターは `domain` を直接は宣言しません。

```mermaid
graph TD
    app --> adapterHttp[adapter-http]
    app --> adapterPersistence[adapter-persistence]
    adapterHttp --> application
    adapterPersistence --> application
    application --> domain
    adapterHttp -.->|Kotlin と Rust のみ| domain
    adapterPersistence -.->|Kotlin と Rust のみ| domain
```

TypeScript は、ディレクトリが層で、ポートが独立しています。

```mermaid
graph TD
    adapters --> application
    adapters --> ports
    adapters --> domain
    application --> ports
    application --> domain
    ports --> domain
    config
```

図の読み方:

- どちらも、矢印は**内側（`domain`）に向かう**だけで、内側から外側への矢印はありません。
- 前の図の点線は、上の表で見た差です。Kotlin と Rust のアダプターは `domain` を直接宣言し、Scala は宣言しません。
- TypeScript の `config` は、どの層にも依存せず、どの層からも（この図の範囲では）依存されません。

## 依存の宣言を読む

依存は、各言語のビルド定義に、そのまま書かれています。

**Kotlin**（`adapter-persistence/build.gradle.kts` と `app/build.gradle.kts`）:

```kotlin
// adapter-persistence/build.gradle.kts
api(project(":application"))
api(project(":domain"))

// app/build.gradle.kts
implementation(project(":domain"))
implementation(project(":application"))
implementation(project(":adapter-persistence"))
implementation(project(":adapter-http"))
```

**Rust**（`crates/adapter-persistence/Cargo.toml`）:

```toml
[dependencies]
beergame-application = { path = "../application" }
beergame-domain = { path = "../domain" }
serde_json = "1.0.157"
sqlx = { version = "0.9.1", default-features = false, features = ["runtime-tokio", "postgres", "migrate", "macros", ...
```

**Scala**（`build.sbt`）:

```scala
lazy val application = (project in file("application"))
  .dependsOn(domain)
  .settings(commonSettings)
  .settings(
    libraryDependencies ++= Seq(
      "org.typelevel" %% "cats-effect" % "3.7.1",
      "org.tpolecat" %% "doobie-core" % doobieVersion
    )
  )

lazy val adapterPersistence = (project in file("adapter-persistence"))
  .dependsOn(application, domain % "test->test")
  .settings(commonSettings)
```

読みどころ:

- Kotlin は `api(project(…))` と `implementation(project(…))` を使い分けます。アダプターが `application` と `domain` を `api` で公開するので、`app` から見ると推移的にも見えます。
- Rust は、**外部クレートの依存**（`sqlx`・`serde_json`）が、`adapter-persistence` にだけあります。`crates/domain/Cargo.toml` には `[dependencies]` の節そのものが無く、あるのは試験用の `[dev-dependencies] proptest = "1.12.0"` だけです。**核の実行時の依存が 0 件**であることが、ファイルを開けば読めます。
- Scala は、`application` が `cats-effect` と `doobie-core` に依存します。**データベースのライブラリの一部が、`application` の層にある**ことが、依存の宣言から読めます。`adapterPersistence` の `domain % "test->test"` は、試験のコードだけが `domain` の試験を共有する指定です。本体のコードは `domain` を直接宣言していません（表で見た差の出どころです）。

## 依存の強制

導いた依存は、**そうなっている**ことを示すだけです。**そうしか書けない**ようにするのは、別の仕組みです。

| 言語 | 強制の仕組み |
| :--- | :--- |
| Kotlin | Gradle のモジュール分割。依存の無いモジュールの型は、参照できない |
| Rust | Cargo のクレート分割。依存の無いクレートの型は、参照できない |
| Scala | sbt のプロジェクト分割（`dependsOn`）。`build.sbt` の冒頭に「層の境界は sbt のプロジェクトと dependsOn で守る」と書いている |
| TypeScript | ESLint の `no-restricted-imports`。`eslint.config.js` が、層ごとに禁止する層を並べる |

`apps/beer-game-ts/eslint.config.js` の該当部分は次のとおりです。

```javascript
// 層の依存: domain → (なし) / ports → domain / application → domain, ports / adapters → 内側すべて
const forbid = (...names) => ({
  patterns: names.map((n) => ({
    group: [`**/${n}`, `**/${n}/**`],
    message: `この層から ${n} への依存は禁止です（ADR-003）。`,
  })),
});

  {
    files: ['src/domain/**/*.ts'],
    rules: {
      'no-restricted-imports': [
        'error',
        forbid('ports', 'application', 'adapters', 'config'),
      ],
    },
  },
```

TypeScript の `eslint.config.js` には、`forbid('ports', 'application', 'adapters', 'config')` のように、**内側の層が外側を import することを禁じる**規則があります。ビルドが拒否するのではなく、lint が拒否します。違反は、lint の失敗として CI で見つかります。

## 見どころの選び方

マップの見どころは、地図ごとに **7 個前後**です（Kotlin 7、Rust 7、Scala 7、TypeScript 7）。上限は 10 個で、多すぎると見どころになりません。

アーキテクチャのマップでは、4 言語とも次の見どころを持ちます。

| 区分 | Kotlin | Rust | Scala | TypeScript |
| :--- | :--- | :--- | :--- | :--- |
| 核 | `Disclosure`、`decideSession`、`simulateWeek` | `decide_session`、`simulate_week` | `Session.handle`、`simulateWeek` | `saveDecision`、`simulateWeek` |
| 境界 | `Ports` | `EventStore`、`execute_decision` | `EventStore`、`Ports` | `createApplication`、`UnitOfWork` |
| 組み立て | `appPorts` | （区分なし） | `Wiring` | `composeApplication` |
| 副作用 | `JdbcEventStore`、`Route.commandRoutes` | `router`、`session_statements`、`PgEventStore` | `DoobieEventStore`、`Routes` | `buildServer`、`PgUnitOfWork` |

区分の名前は、4 言語とも「核・境界・組み立て・副作用」です。数は違います。Kotlin の核は 3 個（`Disclosure` を含む）、Rust は「組み立て」の区分を持たず、境界に `execute_decision` を置きます。**区分ごとの個数を、4 言語でそろえることは、まだしていません。**

## この章のまとめ

- 層の依存は、Kotlin・Rust・Scala はビルド定義から、TypeScript は `import` から導く。
- 強制する仕組みは、Kotlin・Rust・Scala はモジュール分割（ビルド）、TypeScript は ESLint である。
- 見どころは、地図ごとに 7 個前後。区分の分け方は、言語で少し違う。
