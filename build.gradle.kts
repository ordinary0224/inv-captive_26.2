plugins {
    kotlin("jvm") version "2.4.10"
    id("io.papermc.paperweight.userdev") version "2.0.0-beta.21"
    id("com.gradleup.shadow") version "9.6.1"
}

group = project.property("pluginGroup").toString()
version = project.property("pluginVersion").toString()

repositories {
    mavenCentral()
}

dependencies {
    // Paper 서버 전체(NMS 포함)를 통째로 가져온다.
    // 예전의 paper-api + spigot 조합을 이거 하나가 대체함.
    paperweight.paperDevBundle("26.2.build.87-stable")

    // 서버에 Kotlin 플러그인을 따로 깔지 않고 jar 안에 넣어서 배포한다.
    implementation(kotlin("stdlib"))
}

kotlin {
    jvmToolchain(25)
}

tasks {
    processResources {
        val props = mapOf(
            "pluginName" to project.property("pluginName"),
            "pluginMain" to project.property("pluginMain"),
            "version" to project.version,
        )
        inputs.properties(props)
        filesMatching("**/*.yml") {
            expand(props)
        }
    }

    shadowJar {
        archiveBaseName.set(project.property("pluginName").toString())
        archiveVersion.set("") // 서버 플러그인 자동 갱신용
        archiveClassifier.set("") // 'all' 접미사 제거
    }

    build {
        dependsOn(shadowJar)
    }

    // 빌드한 플러그인을 테스트 서버에 바로 넣는다: ./gradlew paper
    register<Copy>("paper") {
        dependsOn(shadowJar)
        from(shadowJar)
        into(File(rootDir, ".paper/plugins"))
    }
}
