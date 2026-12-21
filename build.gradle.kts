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
