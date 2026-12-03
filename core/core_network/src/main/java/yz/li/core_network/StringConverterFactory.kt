package yz.li.core_network

import okhttp3.ResponseBody
import retrofit2.Converter
import retrofit2.Retrofit
import java.lang.reflect.Type

/**
 * desc:
 * createed by liyuzheng on 2023/8/24 21:47
 */
class StringConverterFactory : Converter.Factory() {
    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit
    ): Converter<ResponseBody, *>? {
        // 修改原因：原实现对任意 Type 都返回 String converter，会误吞其他类型的解析；这里只对 String 生效。
        if (type != String::class.java) return null
        return Converter<ResponseBody, String> { value -> value.string() }
    }
}