import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.androidMultiplatformLibrary)
}

val syncPolicyWeights = tasks.register<Copy>("syncPolicyWeights") {
    from(rootProject.file("core/solver/assets/tres_fute_policy_3p.bin"))
    into(layout.buildDirectory.dir("generated/policyResources/files"))
}

compose.resources {
    customDirectory(
        sourceSetName = "commonMain",
        directoryProvider = syncPolicyWeights.map { layout.buildDirectory.dir("generated/policyResources").get() },
    )
}

kotlin {
    android {
        namespace = "com.tresfute.kmp.app.shared"
        compileSdk = libs.versions.androidCompileSdk.get().toInt()
        minSdk = libs.versions.androidMinSdk.get().toInt()
        androidResources {
            enable = true
        }
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(projects.core.mvi)
            api(projects.core.engine)
            api(projects.core.storage)
            api(projects.core.solver)
            api(projects.feature.companion)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
        }
        named("desktopMain").dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutines.swing)
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.tresfute.kmp.app.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "TresFuteCompanion"
            packageVersion = "1.0.0"
        }
    }
}
