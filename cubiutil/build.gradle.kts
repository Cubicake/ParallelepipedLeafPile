plugins {
    id("leafpile.library")
}

dependencies {
    implementation(project(":concurrentutil"))
    api(libs.it.unimi.dsi.fastutil)
    compileOnly("org.jetbrains:annotations:24.0.1")
}

tasks.withType<Jar>().configureEach {
    from("LICENSE") { into("META-INF") }
}
