package yz.li.core_player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import timber.log.Timber

/**
 * 通知栏管理类。
 *
 * 把“通知栏样式提供者”和“点击通知栏回到 App 的 PendingIntent”从播放服务中拆出来，
 * 便于以后统一调整通知栏图标、渠道名称或点击行为，而不影响播放逻辑。
 *
 * 当前使用 Media3 默认通知栏：
 * - 自动展示标题、副标题、封面；
 * - 自动展示播放/暂停、上一首、下一首；
 * - 下一首命令由 MediaSession 直接转发给 ExoPlayer，队列会自动前进。
 */
class CorePlayerNotificationManager(private val context: Context) {

    /** 创建 Media3 通知栏提供者。 */
    @OptIn(UnstableApi::class)
    fun createProvider() = DefaultMediaNotificationProvider(context).also {
        Timber.tag(TAG).d("media notification provider created")
    }

    /**
     * 创建通知栏主体点击时的 PendingIntent。
     *
     * 使用宿主的 launcher intent，不依赖任何业务 Activity；
     * 因此该模块只要求宿主 App 有桌面入口即可。
     */
    fun createSessionActivity(): PendingIntent {
        var launcherFound = true
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent().setPackage(context.packageName).also { launcherFound = false }
        Timber.tag(TAG).i("createSessionActivity: launcherFound=%s", launcherFound)

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE_SESSION_ACTIVITY,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        ).also {
            Timber.tag(TAG).d(
                "sessionActivity PendingIntent created, requestCode=%d",
                REQUEST_CODE_SESSION_ACTIVITY
            )
        }
    }

    private companion object {
        const val TAG = "CorePlayerNotificationManager"
        const val REQUEST_CODE_SESSION_ACTIVITY = 1001
    }
}
