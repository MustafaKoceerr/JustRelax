plugins {
    id("justrelax.android.feature.ui")
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:playback"))
    implementation(project(":feature:saved"))
}
