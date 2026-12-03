package yz.li.domain.common_ui.widget

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.View.OnClickListener
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.core.graphics.toColorInt
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import yz.li.domain.common_ui.R
import yz.li.domain.common_ui.databinding.MusicHeaderBinding

/**
 * 通用顶部 header。
 *
 * 组件不内置预设样式：标题、副标题、左右按钮图标全部由 XML 属性配置，
 * 也可在运行时通过 setter 覆盖。默认所有内容隐藏，由 XML 的 style 决定具体样式。
 * 按钮使用与底部导航同款毛玻璃效果，需调用 [setContentSource] 传入页面采样源。
 */
class MusicHeaderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val binding = MusicHeaderBinding.inflate(LayoutInflater.from(context), this)

    init {
        setTitle(null)
        setSubtitle(null)
        setLeftIcon(null)
        setRightIcon(null)
        setRightSecondaryIcon(null)
        setTitleCentered(false)
        if (attrs != null) applyAttributes(attrs, defStyleAttr)
    }

    private fun applyAttributes(attrs: AttributeSet, defStyleAttr: Int) {
        val a = context.obtainStyledAttributes(attrs, R.styleable.MusicHeaderView, defStyleAttr, 0)
        try {
            a.getString(R.styleable.MusicHeaderView_headerTitle)?.let(::setTitle)
            setSubtitle(a.getString(R.styleable.MusicHeaderView_headerSubtitle))
            drawableRes(a, R.styleable.MusicHeaderView_headerLeftIcon)?.let(::setLeftIcon)
            drawableRes(a, R.styleable.MusicHeaderView_headerRightIcon)?.let(::setRightIcon)
            drawableRes(a, R.styleable.MusicHeaderView_headerRightSecondaryIcon)
                ?.let(::setRightSecondaryIcon)
            if (a.hasValue(R.styleable.MusicHeaderView_headerTitleCentered)) {
                setTitleCentered(
                    a.getBoolean(R.styleable.MusicHeaderView_headerTitleCentered, false)
                )
            }
        } finally {
            a.recycle()
        }
    }

    @DrawableRes
    private fun drawableRes(
        a: android.content.res.TypedArray,
        index: Int
    ): Int? = a.getResourceId(index, 0).takeIf { it != 0 }

    /** 设置毛玻璃采样源，通常传入铺满屏幕的 NavHostFragment。 */
    fun setContentSource(view: View?) {
        binding.leftButton.setContentSource(view)
        binding.rightButton.setContentSource(view)
        binding.rightSecondaryButton.setContentSource(view)
    }

    fun setTitle(text: CharSequence?) {
        binding.title.text = text ?: ""
        binding.title.isVisible = !text.isNullOrEmpty()
    }

    fun setSubtitle(text: CharSequence?) {
        binding.subtitle.text = text ?: ""
        binding.subtitle.isVisible = !text.isNullOrEmpty()
    }

    /** 左侧按钮图标；传 null 时连占位容器一起隐藏，不占用标题空间。 */
    fun setLeftIcon(@DrawableRes iconRes: Int?) {
        binding.leftSlot.isVisible = iconRes != null
        binding.leftButton.isVisible = iconRes != null
        if (iconRes != null) binding.leftButton.setImageResource(iconRes)
    }

    fun setRightIcon(@DrawableRes iconRes: Int?) {
        binding.rightButton.isVisible = iconRes != null
        if (iconRes != null) binding.rightButton.setImageResource(iconRes)
    }

    /** 右侧次按钮（如搜索）；传 null 时隐藏该按钮。 */
    fun setRightSecondaryIcon(@DrawableRes iconRes: Int?) {
        binding.rightSecondaryButton.isVisible = iconRes != null
        if (iconRes != null) binding.rightSecondaryButton.setImageResource(iconRes)
    }

    /** 居中样式：标题变小、变灰并水平居中，用于“正在播放”。 */
    fun setTitleCentered(centered: Boolean) {
        binding.title.updateLayoutParams<LinearLayout.LayoutParams> {
            width = if (centered) {
                LinearLayout.LayoutParams.MATCH_PARENT
            } else {
                LinearLayout.LayoutParams.WRAP_CONTENT
            }
            gravity = if (centered) Gravity.CENTER else Gravity.START
        }
        binding.title.textSize = if (centered) 16f else 22f
        binding.title.setTextColor(if (centered) "#9AA7C2".toColorInt() else Color.WHITE)
    }

    fun setOnLeftClickListener(listener: OnClickListener?) {
        binding.leftButton.setOnClickListener(listener)
    }

    fun setOnRightClickListener(listener: OnClickListener?) {
        binding.rightButton.setOnClickListener(listener)
    }

    fun setOnRightSecondaryClickListener(listener: OnClickListener?) {
        binding.rightSecondaryButton.setOnClickListener(listener)
    }
}
