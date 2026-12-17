plugins {
    id("justrelax.android.feature.ui")
}

dependencies {
    // Screen tests run on Robolectric.
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
