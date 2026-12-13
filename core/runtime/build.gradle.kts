plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)
    jvm()

    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.coroutines.core)
                implementation(project(":core:dsl"))
                implementation(project(":core:selector"))
                implementation(project(":data:model"))
                implementation(project(":data:http"))
                implementation(project(":data:parse"))
            }
        }
        val jvmTest by getting {
            dependencies {
                implementation(libs.junit)
                implementation(libs.kotest.runner.junit5)
                implementation(libs.kotest.assertions.core)
                implementation(libs.okhttp)
                implementation(libs.mockwebserver)
                implementation(project(":data:http"))
                implementation(project(":data:parse"))
            }
        }
    }
}
