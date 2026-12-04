plugins {
    `kotlin-dsl`
}

repositories {
    gradlePluginPortal()
    maven("https://maven.fabricmc.net/")
    maven("https://maven.neoforged.net/releases/")
    maven("https://maven.terraformersmc.com/releases/")
}

dependencies {
    implementation(libs.kotlin)

    implementation(libs.licenser)
    implementation(libs.shadow)
    implementation(libs.loom)
    implementation(libs.neoforge.moddev)

    implementation(libs.blossom)
    implementation(libs.ideaExt)
}