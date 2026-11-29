// Shared by every module: `./gradlew :modules:<name>:dexModule` compiles the module to a DEX jar
// (build/module/<name>.jar) that the keyboard can load. Publish it with tools/package_module.py.

val sdkDir: String = System.getenv("ANDROID_HOME")
    ?: rootProject.file("local.properties").takeIf { it.exists() }
        ?.readLines()?.firstOrNull { it.startsWith("sdk.dir=") }?.substringAfter("=")
    ?: error("Set ANDROID_HOME or sdk.dir in local.properties")

tasks.register("dexModule", Exec::class) {
    group = "pastaboard"
    description = "Compiles this module to a DEX jar the keyboard can load."
    dependsOn("jar", ":module-api:jar")
    val jar = tasks.named("jar", Jar::class).flatMap { it.archiveFile }
    val out = layout.buildDirectory.file("module/${project.name}.jar")
    inputs.file(jar)
    outputs.file(out)
    doFirst { out.get().asFile.parentFile.mkdirs() }
    val isWindows = System.getProperty("os.name").startsWith("Windows")
    val d8 = file("$sdkDir/build-tools/37.0.0/d8" + if (isWindows) ".bat" else "")
    commandLine(
        d8.absolutePath, "--release", "--min-api", "26",
        "--lib", "$sdkDir/platforms/android-37.2/android.jar",
        "--classpath", project(":module-api").layout.buildDirectory.file("libs/module-api.jar").get().asFile.absolutePath,
        "--output", out.get().asFile.absolutePath,
        jar.get().asFile.absolutePath,
    )
}
