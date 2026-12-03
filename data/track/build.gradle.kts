plugins {
    alias(libs.plugins.lyzmusic.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "yz.li.data.track"
}

dependencies {
    api(libs.kotlinx.serialization.json)
}