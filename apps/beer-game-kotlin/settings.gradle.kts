// ---- 依存の取得先（プラグインとライブラリ）----
// Maven Central（repo.maven.apache.org）は GitHub Actions の runner の IP に 429 Too Many Requests を返すことがあり、
// 並列のジョブ（test・detekt・PMD・@ui・docker build）が同時に取りに行くと CI が落ちていた（2026-12 の develop で再発）。
// そこで、ライブラリは Google が運営する Maven Central のミラー（同じ成果物）だけから取る。本家を予備に並べると、
// 版の範囲（例: jspecify の [1.0.0,2.0.0)）の解決で全リポジトリの maven-metadata.xml を引くため、本家の 429 で結局落ちる（実測）。
// プラグインは、ミラーを先に引き、Gradle 固有のプラグイン（ktlint・detekt など）だけを Plugin Portal から取る。
// 取得の再試行は gradle.properties（systemProp.org.gradle.internal.repository.*）で増やしている。
// 取得先はここだけで宣言する（各 build.gradle.kts の repositories は FAIL_ON_PROJECT_REPOS で禁じる）。
pluginManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        gradlePluginPortal()
    }
}

// pluginManagement は他の文より先に評価されるため、上ではこの定数を参照できない（同じ URL を直接書いている）。
val mavenCentralMirror = "https://maven-central.storage-download.googleapis.com/maven2/"

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven(mavenCentralMirror)
    }
}

rootProject.name = "beer-game-kotlin"

include("domain", "application", "adapter-persistence", "adapter-http", "app")
