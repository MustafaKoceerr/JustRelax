plugins {
    id("justrelax.android.feature.ui")
}

dependencies {
    // Adding a sound: the file picker, the ViewModel that imports the picked file, and the picked file's type.
    implementation(project(":feature:mysounds:ui"))
    implementation(project(":core:media"))
}
