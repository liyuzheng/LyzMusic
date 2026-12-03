package yz.li.core_player.demo

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import timber.log.Timber
import yz.li.core_player.CorePlayerError
import yz.li.core_player.CorePlayerState
import java.util.Locale

/**
 * 播放器示例 Fragment。
 *
 * 该 Fragment 使用纯代码构建 UI，避免示例依赖特定布局资源。
 * 它演示：
 * 1. 申请 Android 13+ 通知栏权限；
 * 2. 收集播放器状态并更新 UI；
 * 3. 收集自定义错误；
 * 4. 播放/暂停、上一首、下一首、进度、随机、循环控制；
 * 5. 通知栏点击下一首后，根据 state.currentIndex 自动翻页。
 */
class DemoPlayerFragment : Fragment() {

    private lateinit var viewModel: DemoPlayerViewModel

    private lateinit var titleView: TextView
    private lateinit var artistView: TextView
    private lateinit var indexView: TextView
    private lateinit var progressView: TextView
    private lateinit var queueView: TextView
    private lateinit var extraView: TextView
    private lateinit var repeatView: TextView
    private lateinit var playButton: Button
    private lateinit var previousButton: Button
    private lateinit var nextButton: Button
    private lateinit var repeatButton: Button
    private lateinit var shuffleSwitch: Switch
    private lateinit var seekBar: SeekBar

    private var suppressShuffleCallback = false

    /** Android 13+ 通知栏权限申请器。 */
    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            Timber.tag(TAG).i("POST_NOTIFICATIONS granted=%s", granted)
            if (!granted) {
                Toast.makeText(
                    requireContext(),
                    "未授权通知，通知栏控制不可用",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return createContentView(requireContext())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel = ViewModelProvider(this)[DemoPlayerViewModel::class.java]
        requestNotificationPermissionIfNeeded()
        viewModel.preparePlaylist()
        observePlayer()
        bindControls()
    }

    /** 用纯代码创建示例界面，方便直接复制到任意项目中。 */
    private fun createContentView(context: Context): View {
        val scrollView = ScrollView(context)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        scrollView.addView(
            root,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        titleView = TextView(context).apply {
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
        }
        artistView = TextView(context)
        indexView = TextView(context)
        progressView = TextView(context)
        queueView = TextView(context)
        extraView = TextView(context)
        repeatView = TextView(context)

        previousButton = Button(context).apply { text = "上一首" }
        playButton = Button(context).apply { text = "播放" }
        nextButton = Button(context).apply { text = "下一首" }
        repeatButton = Button(context).apply { text = "切换循环模式" }
        shuffleSwitch = Switch(context).apply { text = "随机播放" }
        seekBar = SeekBar(context)

        val controlRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        controlRow.addView(previousButton, wrapContent())
        controlRow.addView(playButton, wrapContent())
        controlRow.addView(nextButton, wrapContent())

        listOf(
            titleView,
            artistView,
            indexView,
            progressView,
            seekBar,
            queueView,
            extraView,
            repeatView,
            controlRow,
            shuffleSwitch,
            repeatButton
        ).forEach { root.addView(it, matchParentWrapContent()) }

        return scrollView
    }

    /** 收集状态与错误 Flow。 */
    private fun observePlayer() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {

                launch {
                    viewModel.state.collect { state ->
                        renderState(state)
                    }
                }

                launch {
                    viewModel.errors.collect { error ->
                        showError(error)
                    }
                }
            }
        }
    }

    /** 根据状态刷新 UI；通知栏下一首后也会走到这里，实现自动翻页。 */
    private fun renderState(state: CorePlayerState) {
        val item = state.currentItem
        titleView.text = item?.title ?: "暂无播放"
        artistView.text = item?.artist.orEmpty()

        val current = if (state.currentIndex >= 0) state.currentIndex + 1 else 0
        indexView.text = "当前：${current}/${state.playlist.size}"
        // 如果业务侧使用 ViewPager，可在这里调用：
        // viewPager.setCurrentItem(state.currentIndex.coerceAtLeast(0), true)

        playButton.text = if (state.isPlaying) "暂停" else "播放"

        seekBar.max = state.durationMs.toInt().coerceAtLeast(1)
        seekBar.progress = state.positionMs.toInt().coerceAtMost(seekBar.max)
        progressView.text = "${formatTime(state.positionMs)} / ${formatTime(state.durationMs)}"

        queueView.text = "队列数量：${state.playlist.size}"
        extraView.text = "自定义字段 albumId = ${item?.extras?.get("albumId") ?: "无"}"
        repeatView.text = when (state.repeatMode) {
            androidx.media3.common.Player.REPEAT_MODE_ONE -> "循环模式：单曲循环"
            androidx.media3.common.Player.REPEAT_MODE_ALL -> "循环模式：列表循环"
            else -> "循环模式：不循环"
        }

        suppressShuffleCallback = true
        shuffleSwitch.isChecked = state.shuffleModeEnabled
        suppressShuffleCallback = false
    }

    /** 根据自定义错误类型给出不同提示。 */
    private fun showError(error: CorePlayerError) {
        Timber.tag(TAG).e("showError: %s, message=%s", error.javaClass.simpleName, error.message)
        val message = when (error) {
            is CorePlayerError.SessionConnectFailed -> "播放服务连接失败"
            is CorePlayerError.InvalidPlaylist -> error.message
            is CorePlayerError.NetworkError -> "网络异常，请检查网络"
            is CorePlayerError.SourceError -> "音频资源不可用"
            is CorePlayerError.DecodeError -> "音频解码失败"
            is CorePlayerError.PlaybackError -> error.message
            is CorePlayerError.Unknown -> "未知播放错误"
        }
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    /** 绑定所有播放器控制入口。 */
    private fun bindControls() {
        previousButton.setOnClickListener { viewModel.previous() }
        playButton.setOnClickListener { viewModel.playOrPause() }
        nextButton.setOnClickListener { viewModel.next() }
        repeatButton.setOnClickListener { viewModel.cycleRepeatMode() }

        shuffleSwitch.setOnCheckedChangeListener { _, checked ->
            if (!suppressShuffleCallback) {
                viewModel.setShuffle(checked)
            }
        }

        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    progressView.text = "${formatTime(progress.toLong())} / ${formatTime(seekBar?.max?.toLong() ?: 0L)}"
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                seekBar?.progress?.toLong()?.let { viewModel.seekTo(it) }
            }
        })
    }

    /** Android 13+ 需要运行时申请通知权限，否则通知栏不会显示。 */
    private fun requestNotificationPermissionIfNeeded() {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun formatTime(ms: Long): String {
        if (ms <= 0) return "00:00"
        val totalSeconds = ms / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun wrapContent(): ViewGroup.LayoutParams {
        return ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun matchParentWrapContent(): ViewGroup.LayoutParams {
        return ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private companion object {
        const val TAG = "DemoPlayerFragment"
    }
}
