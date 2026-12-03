plugins {
    alias(libs.plugins.lyzmusic.android.library)
}

android {
    namespace = "yz.li.core_player"
}

dependencies {
    // ExoPlayer 负责实际解码播放，MediaSession 负责通知栏与外部控制器。
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.timber)

    // demo 包中的示例代码所需依赖；业务接入 player 本身不需要这些。
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
}
