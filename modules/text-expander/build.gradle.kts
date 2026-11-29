// A Pastaboard module. Build with:  ./gradlew :modules:<name>:dexModule
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        // Modules run on the keyboard's own Kotlin runtime; skip null-check helpers to stay tiny.
        freeCompilerArgs.addAll("-Xno-param-assertions", "-Xno-call-assertions", "-Xno-receiver-assertions")
    }
}

dependencies {
    compileOnly(project(":module-api"))
}

apply(from = "../dex.gradle.kts")

dependencies {
    testImplementation(project(":module-api"))
    testImplementation(kotlin("test"))
}

tasks.test { useJUnitPlatform() }
