// A Pastaboard module, compiled into the app (see BuiltInModules.kt).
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

dependencies {
    testImplementation(project(":module-api"))
    testImplementation(kotlin("test"))
}

tasks.test { useJUnitPlatform() }
