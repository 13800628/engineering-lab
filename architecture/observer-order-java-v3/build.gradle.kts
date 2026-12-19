import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    java          // Javaのコンパイル・テストの基本機能
    application   // `./gradlew run` で main を実行できるようにする
}

repositories {
    mavenCentral()
}

dependencies {
    // BOM(部品表)で JUnit 関連のバージョンを1か所に揃える。
    testImplementation(platform("org.junit:junit-bom:5.14.5"))
    testImplementation("org.junit.jupiter:junit-jupiter")

    // Gradle 9 では、テスト実行用に junit-platform-launcher を明示するのが推奨。
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain {
        // 最新LTSのJDK 25。Gradleを動かすJDKとは別に、コンパイルとテストのJDKを固定する。
        languageVersion = JavaLanguageVersion.of(25)
    }
}

application {
    mainClass = "observerorder.Main"
}

tasks.test {
    useJUnitPlatform {
        // 探索的テスト(@Tag("exploratory"))は、通常の test からは除外する。
        // 非決定的な観察や、約30秒かかるシナリオを含むため。
        excludeTags("exploratory")
    }

    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL

        // UNORDERED のテストは「観測できた不整合の件数」を標準出力に表示するので、
        // コンソールにも流す。
        showStandardStreams = true
    }
}

// 探索的テスト専用のタスク: ./gradlew exploratoryTest
val exploratoryTest by tasks.registering(Test::class) {
    description = "Runs exploratory tests (non-deterministic observations and characterization)."
    group = "verification"

    // test と同じコンパイル済みクラスと classpath を使い、タグで絞り込む。
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform {
        includeTags("exploratory")
    }

    // 失敗してもビルドを止めない。全シナリオの結果を、最後まで見たいため。
    // (FAILED の行は表示される)
    ignoreFailures = true

    // 結果が実行ごとに変わるので、「入力が同じだから省略」という up-to-date 判定をさせない。
    outputs.upToDateWhen { false }

    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
        showStandardStreams = true // [observe] の行を見るために必要
    }
}