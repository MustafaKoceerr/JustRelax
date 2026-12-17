plugins {
    id("justrelax.android.feature.ui")
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:playback"))
    implementation(project(":feature:saved"))
    // Back goes to the previous page of the introduction.
    implementation(libs.androidx.activity.compose)

    // Screen tests run on Robolectric.
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
