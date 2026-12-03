plugins {
    alias(libs.plugins.lyzmusic.feature.library)
}

android {
    namespace = "yz.li.feature.home"
}

dependencies {
    implementation(projects.domain.commonUi)
}