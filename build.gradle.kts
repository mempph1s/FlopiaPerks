plugins {
    java
}

group = "com.flopia"
version = "2.0.0"

val paperApiVersion: String by project
val luckpermsApiVersion: String by project

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Настоящий Paper API и LuckPerms API. Оба предоставляются сервером во время работы,
    // поэтому в JAR не упаковываются.
    compileOnly("io.papermc.paper:paper-api:$paperApiVersion")
    compileOnly("net.luckperms:api:$luckpermsApiVersion")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.jar {
    archiveBaseName.set("FlopiaPerks")
    archiveClassifier.set("")
    // Результат: build/libs/FlopiaPerks-2.0.0.jar
}
