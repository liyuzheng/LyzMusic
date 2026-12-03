package yz.li.music.initializer

import android.content.Context
import androidx.startup.Initializer
import com.tencent.mmkv.MMKV
import timber.log.Timber
import yz.li.core_tools.exts.debug
import yz.li.domain.network.Network

/**
 * @Description: 
 * @Author: yuzhe
 * @CreateDate: 2026/11/18 9:50
 */
class CommonInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        val appContext = context.applicationContext
        debug {
            Timber.plant(object : Timber.DebugTree() {
                override fun createStackElementTag(element: StackTraceElement): String {
                    return "${super.createStackElementTag(element)}.${element.methodName}:${element.lineNumber}"
                }

                override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
                    super.log(priority, tag, "$tag:$message", t)
                }
            })
        }
        MMKV.initialize(appContext)
        // 修改原因：认证拦截器在 domain.network 中；启动后恢复 token 并把拦截器注册进 core_network。
        Network.installNetworkInterceptors()
        Timber.v("MMKV.initialize")
    }

    override fun dependencies(): List<Class<out Initializer<*>?>?> {
        return emptyList()
    }
}