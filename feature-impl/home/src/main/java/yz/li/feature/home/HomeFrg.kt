package yz.li.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.fragment.app.viewModels
import dagger.hilt.android.AndroidEntryPoint
import yz.li.core_mvvm.KeepAliveTabFragment
import yz.li.feature.home.databinding.HomeFrgBinding
import androidx.core.graphics.createBitmap

/**
 * 首页 Fragment。
 *
 * 这里生成一个可上下滚动的随机图片列表，用于验证顶部 header 按钮和底部液态玻璃导航
 * 在内容穿过时产生的放大和模糊效果。
 */
@AndroidEntryPoint
class HomeFrg : KeepAliveTabFragment<HomeFrgBinding>(HomeFrgBinding::inflate) {
    private val mSplashViewModel by viewModels<HomeFrgViewModel>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.header.setContentSource(binding.contentSource)
        binding.header.setSubtitle("12345")
    }

    override fun setupData() {
        addTestImages()
    }

    private fun addTestImages() {
        val container = binding.testImageContainer
        repeat(30) { index ->
            val imageView = ImageView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(180)
                ).apply {
                    bottomMargin = dp(12)
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(20).toFloat()
                    setColor(Color.DKGRAY)
                }
                outlineProvider = ViewOutlineProvider.BACKGROUND
                clipToOutline = true
                setImageBitmap(createTestBitmap(index))
                contentDescription = "测试图片 ${index + 1}"
            }
            container.addView(imageView)
        }
    }

    // 修改原因：测试图不再绘制中间横条，避免误以为是毛玻璃采样产生的黑线。
    private fun createTestBitmap(index: Int): Bitmap {
        val width = 480
        val height = 280
        val bitmap = createBitmap(width, height)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val hue = (index * 47) % 360

        paint.shader = LinearGradient(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            Color.HSVToColor(floatArrayOf(hue.toFloat(), 0.72f, 1f)),
            Color.HSVToColor(floatArrayOf(((hue + 48) % 360).toFloat(), 0.82f, 0.62f)),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        repeat(3) { i ->
            paint.color = Color.argb(60, 255, 255, 255)
            canvas.drawCircle(
                ((index * 97 + i * 211) % width).toFloat(),
                ((index * 53 + i * 139) % height).toFloat(),
                (60 + i * 45 + (index % 3) * 20).toFloat(),
                paint
            )
        }

        return bitmap
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
