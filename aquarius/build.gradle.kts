import java.io.File

// AquariusProxy build of the same plugin. Copies ../src/main/java, rewrites the ZenithProxy
// package prefix and plugin interface to their AquariusProxy names, and compiles against an
// AquariusProxy jar: libs/AquariusProxy.jar, or -Paquarius_jar=/path/AquariusProxy.jar.
plugins { java }

group = rootProject.property("maven_group") as String
version = rootProject.property("plugin_version") as String
val mc = rootProject.property("mc") as String
val pluginId = rootProject.property("plugin_id") as String

java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }
tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
}

val proxyJarPath: String = (findProperty("aquarius_jar") as String?)
    ?: rootProject.layout.projectDirectory.file("libs/AquariusProxy.jar").asFile.absolutePath
val proxyJar = files(proxyJarPath)

dependencies {
    compileOnly(proxyJar)
    annotationProcessor(proxyJar)
}

val sharedSrc = rootProject.layout.projectDirectory.dir("src/main/java")
val sharedTemplates = rootProject.layout.projectDirectory.dir("src/main/templates")
val generatedJava = layout.buildDirectory.dir("generated/sources/aquarius-port/java/main")

val generateAquariusSources = tasks.register("generateAquariusSources") {
    inputs.dir(sharedSrc)
    outputs.dir(generatedJava)
    doLast {
        val src = sharedSrc.asFile
        val out = generatedJava.get().asFile
        out.deleteRecursively()
        var n = 0
        src.walkTopDown().filter { it.isFile && it.extension == "java" }.forEach { f ->
            val dest = File(out, f.relativeTo(src).path)
            dest.parentFile.mkdirs()
            dest.writeText(f.readText(Charsets.UTF_8)
                .replace("com.zenith.", "com.aquarius.")
                .replace("ZenithProxyPlugin", "AquariusProxyPlugin"), Charsets.UTF_8)
            n++
        }
        if (n == 0) throw GradleException("No sources found under $src")
    }
}

val templateProps = mapOf(
    "version" to project.version.toString(), "mc_version" to mc,
    "plugin_id" to pluginId, "maven_group" to project.group.toString())
val generateTemplates = tasks.register<Copy>("generateTemplates") {
    inputs.properties(templateProps)
    from(sharedTemplates)
    into(layout.buildDirectory.dir("generated/sources/templates/java/main"))
    expand(templateProps)
    filteringCharset = "UTF-8"
}

sourceSets.main {
    java.srcDir(generateAquariusSources.map { generatedJava.get() })
    java.srcDir(generateTemplates.map { it.destinationDir })
}

tasks.withType<JavaCompile>().configureEach {
    doFirst {
        if (!File(proxyJarPath).exists()) throw GradleException(
            "AquariusProxy jar not found at $proxyJarPath. Put it at libs/AquariusProxy.jar or pass -Paquarius_jar=...")
    }
}

tasks.jar {
    archiveBaseName.set("AutoAmethyst-AquariusProxy")
}
