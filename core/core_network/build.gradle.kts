plugins {
    alias(libs.plugins.lyzmusic.android.library)
    // 修改原因：ErrorResponse 等 DTO 使用 @Serializable，必须启用插件生成序列化器。
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "yz.li.core_network"
}

dependencies {
    implementation(libs.com.squareup.okhttp3.okhttp)
    implementation(libs.com.squareup.okhttp3.logging.interceptor)
    // 修改原因：显式声明 Retrofit 主库；移除 converter-gson，网络层统一使用 kotlinx.serialization。
    implementation(libs.com.squareup.retrofit2.retrofit)
    // 修改原因：inline 扩展会把 coreTools / 序列化代码内联到调用方，必须用 api 暴露运行时依赖。
    api(projects.core.coreTools)
    api(libs.kotlinx.serialization.json)

    // 修改原因：为错误映射和错误体解析补充回归测试。
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}