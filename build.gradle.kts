plugins {
    java
}

group = "dev.smartmobs"
version = "1.0.0"

// Версию Folia API можно переопределить: gradle build -PfoliaVersion=26.3.build.XX-alpha
val foliaVersion: String = (findProperty("foliaVersion") as String?) ?: "26.3.build.+"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("dev.folia:folia-api:$foliaVersion")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
}

tasks.processResources {
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.jar {
    archiveFileName.set("SmartMobs-${project.version}.jar")
}
