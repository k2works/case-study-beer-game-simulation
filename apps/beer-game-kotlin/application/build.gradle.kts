// application は domain にだけ依存する。adapter-* と、Ktor・JDBC・ログの基盤には依存しない。
dependencies {
    api(project(":domain"))
    // ChangeNotifier が Flow を、EventStore が suspend を公開するので api にする。
    api(libs.coroutines.core)
    // プロパティベーステスト用（テストだけ。観戦の開示が受けた注文に依らないことの検査。B19。版は kotest に揃える）。
    testImplementation("io.kotest:kotest-property:${libs.versions.kotest.get()}")
}
