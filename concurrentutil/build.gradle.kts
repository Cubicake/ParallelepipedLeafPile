plugins {
    id("leafpile.library")
}

dependencies {
    api(project(":common"))
    compileOnly("org.jetbrains:annotations:24.0.1")
    api(libs.it.unimi.dsi.fastutil)
    implementation(libs.org.slf4j.slf4j.api)
    implementation(libs.net.java.dev.jna)
}

// Consumers may use VarHandles to access Minecraft, mod, or other GAMELIBRARY
// classes. NeoForge must load this JAR as a game library for that access to work.
tasks.jar {
    manifest {
        attributes("FMLModType" to "GAMELIBRARY")
    }
}
