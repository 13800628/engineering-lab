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
    useJUnitPlatform()

    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL

        // UNORDERED のテストは「観測できた不整合の件数」を標準出力に表示するので、
        // コンソールにも流す。
        showStandardStreams = true
    }
}