plugins {
    kotlin("jvm")
    id("xyz.jpenilla.run-paper")
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.codemc.org/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.+")
    compileOnly("de.miraculixx:kpaper:1.2.1")
    compileOnly("dev.jorel:commandapi-paper-core:12.0.0")
    implementation("dev.jorel:commandapi-kotlin-paper:12.0.0")
    implementation("dev.jorel:commandapi-kotlin-core:12.0.0")
    implementation("dev.jorel:commandapi-paper-shade:12.0.0")
}

tasks.runServer {
    minecraftVersion("26.2")
}
