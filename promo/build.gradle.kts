plugins { kotlin("jvm") version "2.4.21"; kotlin("plugin.compose") version "2.4.21"; id("org.jetbrains.compose") version "1.13.0"; application }
dependencies { implementation(compose.desktop.linux_x64); implementation("org.jetbrains.compose.material3:material3:1.13.0") }
val shared by tasks.registering(Sync::class) {
    from("/home/claude/snoring-cat/dua-tracker/app/src/main/java"); into(layout.buildDirectory.dir("shared"))
    include("**/ui/Backdrops.kt", "**/ui/BackgroundStyles.kt", "**/ui/theme/*.kt")
}
kotlin { sourceSets.main { kotlin.srcDir(shared) } }
application { mainClass.set("MainKt") }
tasks.register("cp") { val f = sourceSets["main"].runtimeClasspath; dependsOn("classes"); doLast { file("cp.txt").writeText(f.asPath) } }
