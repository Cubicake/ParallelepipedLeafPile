// Standalone builds publish the libraries separately. RaycastedAntiESP
// includes this checkout as a single :leafpile subproject and shades its jar.
if (project != rootProject) {
    apply(plugin = "java-library")

    repositories {
        mavenCentral()
    }

    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(21))
        val modules = listOf("common", "concurrentutil", "cubiutil")
        for (sourceSet in listOf("main", "test")) {
            sourceSets.named(sourceSet) {
                java.setSrcDirs(modules.map { "$it/src/$sourceSet/java" })
            }
        }
    }

    dependencies {
        "api"(libs.it.unimi.dsi.fastutil)
        "implementation"(libs.org.slf4j.slf4j.api)
        "implementation"(libs.net.java.dev.jna)
        "compileOnly"("org.jetbrains:annotations:24.0.1")
        "testImplementation"(libs.org.junit.jupiter.junit.jupiter)
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
    }

    tasks.named<Test>("test") {
        useJUnitPlatform()
    }

    tasks.named<Jar>("jar") {
        from("cubiutil/LICENSE") {
            into("META-INF")
            rename { "LICENSE-cubiutil" }
        }
    }
}

// The standalone concurrentutil library and the embedded :leafpile project
// compile the same maps. Keep the generator itself off the library classpath.
val leafPileDir = layout.projectDirectory
val mapProject = if (project == rootProject) project(":concurrentutil") else project
mapProject.run {
    pluginManager.withPlugin("java") {
        val templatesDir = leafPileDir.dir("templates")
        val toolchains = extensions.getByType<JavaToolchainService>()
        val compileGenerator = tasks.register<JavaCompile>("compileMapGenerator") {
            javaCompiler.set(toolchains.compilerFor { languageVersion.set(JavaLanguageVersion.of(21)) })
            source(templatesDir.asFileTree.matching { include("*.java") })
            classpath = files()
            destinationDirectory.set(layout.buildDirectory.dir("map-generator/classes"))
        }

        val generatedMaps = layout.buildDirectory.dir("generated/sources/maps/main/java")
        val generateMaps = tasks.register<JavaExec>("generateConcurrentMaps") {
            javaLauncher.set(toolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) })
            classpath(compileGenerator.flatMap { it.destinationDirectory })
            mainClass.set("GenerateSources")
            inputs.files(templatesDir.asFileTree.matching { include("*.txt") })
            outputs.dir(generatedMaps)
            args(templatesDir.asFile, generatedMaps.get().asFile)
        }

        extensions.configure<JavaPluginExtension> {
            sourceSets.named("main") {
                // Older checkouts may still contain ignored gen_sources.sh output.
                val legacyMaps = leafPileDir.asFile.resolve(
                    "concurrentutil/src/main/java/ca/spottedleaf/concurrentutil/map/concurrent"
                )
                java.exclude { it.file.startsWith(legacyMaps) }
                java.srcDir(generateMaps)
            }
        }
    }
}
