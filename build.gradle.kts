plugins {
    id("com.android.application") version "8.9.2" apply false
    id("com.android.library") version "8.9.2" apply false
    kotlin("android") version "2.1.21" apply false
    kotlin("multiplatform") version "2.1.21" apply false
    kotlin("plugin.serialization") version "2.1.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21" apply false
}

val ktlintCli by configurations.creating {
    attributes.attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.SHADOWED))
}
val detektCli by configurations.creating

dependencies {
    ktlintCli("com.pinterest.ktlint:ktlint-cli:1.5.0")
    detektCli("io.gitlab.arturbosch.detekt:detekt-cli:1.23.8")
}

for (task in listOf("ktlintCheck", "ktlintFormat")) {
    tasks.register<JavaExec>(task) {
        group = "verification"
        classpath = ktlintCli
        mainClass.set("com.pinterest.ktlint.Main")
        if (task == "ktlintFormat") args("--format")
        args("androidApp/src/**/*.kt", "shared/src/**/*.kt")
    }
}

tasks.register<JavaExec>("detekt") {
    group = "verification"
    classpath = detektCli
    mainClass.set("io.gitlab.arturbosch.detekt.cli.Main")
    args("--input", "androidApp/src,shared/src", "--config", "config/detekt.yml", "--build-upon-default-config")
}
