plugins {
    id("justrelax.kmp.feature")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:playback"))
            implementation(project(":feature:saved"))
            // The order of the groups and the greeting follow the hour in the device's time zone.
            implementation(libs.kotlinx.datetime)
        }
    }
}
