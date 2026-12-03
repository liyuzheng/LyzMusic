package yz.li.domain.common_ui.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.widget.ImageButton
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave

/**
 * 圆形毛玻璃图标按钮。
 *
 * 沿用 [GlassBottomNavView] 的玻璃写法：采样源内容 -> 两轮盒式模糊 ->
 * 半透明玻璃底 + 放大透镜 + 触摸径向高光 + 光带 + 镜面反光 + 描边。
 * 高光只在手指按住期间存在，松开立即清除，不留残影。
 * 需由外部调用 [setContentSource] 传入页面内容容器。
 */
class GlassHeaderButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : androidx.appcompat.widget.AppCompatImageButton(context, attrs, defStyleAttr) {

    private var contentSource: View? = null
    private var bufferBitmap: Bitmap? = null
    private var blurredBitmap: Bitmap? = null
    private var bufferCanvas: Canvas? = null
    private var blurPixels: IntArray? = null
    private var blurScratch: IntArray? = null
    private var bitmapShader: BitmapShader? = null
    private var activeObserver: ViewTreeObserver? = null
    private var attachListener: View.OnAttachStateChangeListener? = null
    private var isCapturing = false
    private var lastCaptureTime = 0L

    private val density = context.resources.displayMetrics.density
    private val blurRadiusPx = (16f * density).toInt().coerceAtLeast(2)
    private val highlightRadius = 32f * density
    private val bandHalfWidth = 20f * density
    private val shaderMatrix = Matrix()
    private val gradientMatrix = Matrix()
    private val bandMatrix = Matrix()

    // 与 GlassBottomNavView 完全一致的玻璃参数。
    private val lensPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 230 }
    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x08FFFFFF.toInt() }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        color = 0xA6FFFFFF.toInt()
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        alpha = 0
    }
    private val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        alpha = 0
    }
    private val specularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private var highlightGradient: RadialGradient? = null
    private var bandGradient: LinearGradient? = null
    private var specularGradient: LinearGradient? = null
    private var baseGradient: LinearGradient? = null

    private val scrollListener = ViewTreeObserver.OnScrollChangedListener { invalidate() }

    init {
        // 显式保证可点击，系统才会在按下/抬起时更新 isPressed 并触发 drawableStateChanged。
        isClickable = true
        setWillNotDraw(false)
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
        highlightGradient = RadialGradient(
            0f, 0f, highlightRadius,
            0xB3FFFFFF.toInt(), 0x00FFFFFF.toInt(),
            Shader.TileMode.CLAMP
        )
        bandGradient = LinearGradient(
            -bandHalfWidth, 0f, bandHalfWidth, 0f,
            intArrayOf(0x00FFFFFF, 0xB3FFFFFF.toInt(), 0x00FFFFFF),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        highlightPaint.shader = highlightGradient
        bandPaint.shader = bandGradient
    }

    /** 设置玻璃效果的采样源；页面滚动时会自动刷新模糊内容。 */
    fun setContentSource(view: View?) {
        if (contentSource === view) {
            attachScrollListener()
            invalidate()
            return
        }
        detachScrollListener()
        contentSource = view
        attachScrollListener()
        invalidate()
    }

    private fun attachScrollListener() {
        detachScrollListener()
        val source = contentSource ?: return
        val observer = source.viewTreeObserver
        if (observer.isAlive) {
            observer.addOnScrollChangedListener(scrollListener)
            activeObserver = observer
            return
        }
        object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                v.removeOnAttachStateChangeListener(this)
                attachListener = null
                attachScrollListener()
                invalidate()
            }

            override fun onViewDetachedFromWindow(v: View) {
                v.removeOnAttachStateChangeListener(this)
                attachListener = null
                detachScrollListener()
            }
        }.also { listener ->
            attachListener = listener
            source.addOnAttachStateChangeListener(listener)
        }
    }

    private fun detachScrollListener() {
        activeObserver?.let { observer ->
            if (observer.isAlive) observer.removeOnScrollChangedListener(scrollListener)
        }
        activeObserver = null
        attachListener?.let { listener ->
            contentSource?.removeOnAttachStateChangeListener(listener)
        }
        attachListener = null
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attachScrollListener()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        setupBuffers(w, h)
    }

    private fun setupBuffers(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return

        bufferBitmap?.recycle()
        blurredBitmap?.recycle()
        bufferBitmap = createBitmap(w, h)
        blurredBitmap = createBitmap(w, h)
        bufferCanvas = Canvas(bufferBitmap!!)
        blurPixels = IntArray(w * h)
        blurScratch = IntArray(w * h)
        bitmapShader = BitmapShader(blurredBitmap!!, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        lensPaint.shader = bitmapShader

        baseGradient = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(0x80FFFFFF.toInt(), 0x66DDE5F0.toInt()),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        specularGradient = LinearGradient(
            0f, 0f, w.toFloat(), 0f,
            intArrayOf(0x00FFFFFF, 0x99FFFFFF.toInt(), 0x00FFFFFF),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        invalidate()
    }

    /** 按压状态变化时立即重绘，高光完全由系统 isPressed 控制。 */
    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
    }

    /** 先绘制玻璃底和高光，再由父类把图标画在最上层。 */
    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        if (bufferBitmap == null ||
            contentSource != null && (isPressed || now - lastCaptureTime >= 24L)
        ) {
            captureContentBelow()
            lastCaptureTime = now
        }

        drawBase(canvas)
        drawMagnifiedContent(canvas)
        drawGlassSurface(canvas)
        super.onDraw(canvas)
    }

    private fun drawBase(canvas: Canvas) {
        val gradient = baseGradient ?: return
        basePaint.shader = gradient
        canvas.drawOval(0f, 0f, width.toFloat(), height.toFloat(), basePaint)
    }

    private fun drawMagnifiedContent(canvas: Canvas) {
        val shader = bitmapShader ?: return
        val centerX = width / 2f
        val centerY = height / 2f
        shaderMatrix.setScale(1.42f, 1.42f, centerX, centerY)
        shader.setLocalMatrix(shaderMatrix)
        canvas.drawOval(0f, 0f, width.toFloat(), height.toFloat(), lensPaint)
    }

    /** 玻璃表面效果：tint、跟随手指的高光与光带、镜面反光、描边。 */
    private fun drawGlassSurface(canvas: Canvas) {
        val right = width.toFloat()
        val bottom = height.toFloat()

        canvas.drawOval(0f, 0f, right, bottom, tintPaint)

        // 高光固定在按钮中心，仅按住期间绘制；松手后系统复位 isPressed，光效立即消失。
        if (isPressed) {
            val centerX = right / 2f
            val centerY = bottom / 2f
            highlightGradient?.let { gradient ->
                gradientMatrix.setTranslate(centerX, centerY)
                gradient.setLocalMatrix(gradientMatrix)
                highlightPaint.alpha = 255
                canvas.drawOval(0f, 0f, right, bottom, highlightPaint)
            }

            bandGradient?.let { gradient ->
                bandMatrix.setTranslate(centerX, 0f)
                gradient.setLocalMatrix(bandMatrix)
                bandPaint.alpha = 230
                canvas.drawOval(0f, 0f, right, bottom, bandPaint)
            }

            specularGradient?.let { gradient ->
                specularPaint.shader = gradient
                specularPaint.alpha = 210
                canvas.drawRoundRect(3f, 1f, right - 6f, 3f, 2f, 2f, specularPaint)
            }
        }

        canvas.drawOval(0f, 0f, right, bottom, strokePaint)
    }

    /** 按屏幕坐标差值截取采样源在按钮区域下方的内容。 */
    private fun captureContentBelow() {
        val source = contentSource ?: return
        if (bufferBitmap == null || bufferCanvas == null) setupBuffers(width, height)
        val bitmap = bufferBitmap ?: return
        val targetCanvas = bufferCanvas ?: return
        if (isCapturing) return

        val locationSelf = IntArray(2)
        val locationSource = IntArray(2)
        getLocationOnScreen(locationSelf)
        source.getLocationOnScreen(locationSource)

        isCapturing = true
        targetCanvas.withSave {
            drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            translate(
                (locationSource[0] - locationSelf[0]).toFloat(),
                (locationSource[1] - locationSelf[1]).toFloat()
            )
            source.draw(this)
        }
        isCapturing = false
        bitmap.density = source.resources.displayMetrics.densityDpi
        blurCapturedContent()
    }

    /** 两轮可分离盒式模糊，近似高斯模糊且无需 RenderScript。 */
    private fun blurCapturedContent() {
        val source = bufferBitmap ?: return
        val output = blurredBitmap ?: return
        val pixels = blurPixels ?: return
        val scratch = blurScratch ?: return
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0 || blurRadiusPx < 1) return

        source.getPixels(pixels, 0, w, 0, 0, w, h)
        boxBlurHorizontal(pixels, scratch, w, h, blurRadiusPx)
        boxBlurVertical(scratch, pixels, w, h, blurRadiusPx)
        boxBlurHorizontal(pixels, scratch, w, h, blurRadiusPx / 2)
        boxBlurVertical(scratch, pixels, w, h, blurRadiusPx / 2)
        output.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
        val window = radius * 2 + 1
        for (y in 0 until height) {
            val row = y * width
            var a = 0
            var r = 0
            var g = 0
            var b = 0
            for (k in -radius..radius) {
                val color = src[row + k.coerceIn(0, width - 1)]
                a += color ushr 24
                r += (color shr 16) and 0xFF
                g += (color shr 8) and 0xFF
                b += color and 0xFF
            }
            for (x in 0 until width) {
                dst[row + x] = pack(a / window, r / window, g / window, b / window)
                val removed = src[row + (x - radius).coerceIn(0, width - 1)]
                val added = src[row + (x + radius + 1).coerceIn(0, width - 1)]
                a += (added ushr 24) - (removed ushr 24)
                r += ((added shr 16) and 0xFF) - ((removed shr 16) and 0xFF)
                g += ((added shr 8) and 0xFF) - ((removed shr 8) and 0xFF)
                b += (added and 0xFF) - (removed and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
        val window = radius * 2 + 1
        for (x in 0 until width) {
            var a = 0
            var r = 0
            var g = 0
            var b = 0
            for (k in -radius..radius) {
                val color = src[(k.coerceIn(0, height - 1)) * width + x]
                a += color ushr 24
                r += (color shr 16) and 0xFF
                g += (color shr 8) and 0xFF
                b += color and 0xFF
            }
            for (y in 0 until height) {
                dst[y * width + x] = pack(a / window, r / window, g / window, b / window)
                val removed = src[(y - radius).coerceIn(0, height - 1) * width + x]
                val added = src[(y + radius + 1).coerceIn(0, height - 1) * width + x]
                a += (added ushr 24) - (removed ushr 24)
                r += ((added shr 16) and 0xFF) - ((removed shr 16) and 0xFF)
                g += ((added shr 8) and 0xFF) - ((removed shr 8) and 0xFF)
                b += (added and 0xFF) - (removed and 0xFF)
            }
        }
    }

    private fun pack(a: Int, r: Int, g: Int, b: Int): Int {
        return (a.coerceIn(0, 255) shl 24) or
                (r.coerceIn(0, 255) shl 16) or
                (g.coerceIn(0, 255) shl 8) or
                b.coerceIn(0, 255)
    }

    override fun onDetachedFromWindow() {
        detachScrollListener()
        bitmapShader = null
        lensPaint.shader = null
        bufferBitmap?.recycle()
        blurredBitmap?.recycle()
        bufferBitmap = null
        blurredBitmap = null
        bufferCanvas = null
        blurPixels = null
        blurScratch = null
        super.onDetachedFromWindow()
    }
}
