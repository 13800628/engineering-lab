import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    java          // Javaのコンパイル・テストの基本機能
    application   // `./gradlew run` で main を実行できるようにする
}

repositories {
    mavenCentral()
}

dependencies {
    // JUnitのBOM(部品表)を使うと、junit-jupiter などの関連部品の
    // バージョンを1か所(ここ)で揃えられる。個別にバージョンを書かなくてよい。
    testImplementation(platform("org.junit:junit-bom:5.14.5"))
    testImplementation("org.junit.jupiter:junit-jupiter")

    // Gradle 9 では、テスト実行時に junit-platform-launcher を
    // 明示的に追加することが推奨されている(バージョンはBOMが決める)。
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain {
        // 最新LTSのJDK 25を使う。Gradle自体を動かすJDKとは別に、
        // コンパイルとテストに使うJDKをここで固定できる。
        languageVersion = JavaLanguageVersion.of(25)
    }
}

application {
    mainClass = "observerorder.Main"
}

tasks.test {
    useJUnitPlatform()

    // 「何のテストが通り、何が落ちたか」をコンソールで分かるようにする。
    // 既定だと成功時はほとんど何も表示されず、動いたのか分かりにくいため。
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}