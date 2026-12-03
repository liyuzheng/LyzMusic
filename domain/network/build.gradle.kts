plugins {
    alias(libs.plugins.lyzmusic.feature.library)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "yz.li.domain.network"
}

dependencies {
    implementation(libs.com.squareup.okhttp3.okhttp)
    implementation(libs.com.squareup.okhttp3.logging.interceptor)
    // 修改原因：移除 converter-gson，统一使用 kotlinx.serialization。
    implementation(projects.core.coreTools)
    // 修改原因：AuthRepo 运行时依赖 core_network 的 NetworkAuth；compileOnly 会导致运行时缺类。
    implementation(projects.core.coreNetwork)
    // 修改原因：AuthStore 运行时依赖 MMKV，原先 compileOnly 同样会在运行时缺类。
    implementation(libs.com.tencent.mmkv.static)
}