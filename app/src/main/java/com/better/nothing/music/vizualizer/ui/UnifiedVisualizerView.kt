package com.better.nothing.music.vizualizer.ui

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.os.PowerManager
import android.view.Display
import android.view.Surface
import android.view.View
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

class UnifiedVisualizerView @JvmOverloads constructor(
    context: Context
) : View(context) {
    private var mFftRaw: IntArray? = null
    private val mPaint = Paint().apply { isAntiAlias = true }
    private val mGlowPaint = Paint().apply { isAntiAlias = true }
    private val mGlowPaintInner = Paint().apply { isAntiAlias = true }
    private val mDensity: Float = resources.displayMetrics.density

    // --- Edge Properties ---
    private var mEdgeEnabled = false
    private var mEdgeThicknessPx = 0
    private var mEdgeSensitivity = 1.0f
    private var mEdgeBarCountHoriz = 20
    private var mEdgeBarCountVert = 40
    private var mEdgeCornerRadiusPx = 0f
    private var mEdgeTopEnabled = true
    private var mEdgeBottomEnabled = true
    private var mEdgeColor = Color.WHITE
    private var mEdgeOpacity = 1.0f
    private var mEdgeGlowBlurRadius = 24f
    private var mEdgeGlowSmooth = true
    private var mEdgeGlowFilter: BlurMaskFilter? = null
    private var mEdgeGlowFilterInner: BlurMaskFilter? = null
    private var mEdgeStyle = VisualizerStyle.BARS

    private var mSmoothedEdgeTop = FloatArray(0)
    private var mSmoothedEdgeBottom = FloatArray(0)
    private var mSmoothedEdgeLeft = FloatArray(0)
    private var mSmoothedEdgeRight = FloatArray(0)
    private var mEdgeGlowPoints = Array(0) { FloatArray(2) }

    private val mEdgePath = Path()
    private val mEdgeGlowPath = Path()
    private val mLensPath = Path()
    private val mLensGlowPath = Path()
    private val mPathMeasure = PathMeasure()
    private val mPos = FloatArray(2)
    private val mTan = FloatArray(2)
    private val mArcRect = RectF()

    // --- Overlay (Navbar) Properties ---
    private var mOverlayEnabled = false
    private var mOverlayWidthPx = 0
    private var mOverlayHeightTopPx = 0
    private var mOverlayHeightBottomPx = 0
    private var mOverlayYOffsetPx = 0
    private var mOverlaySensitivityTop = 1.0f
    private var mOverlaySensitivityBottom = 1.0f
    private var mOverlayTopEnabled = true
    private var mOverlayBottomEnabled = false
    private var mOverlayColor = Color.WHITE
    private var mOverlayOpacity = 1.0f
    private var mOverlayGlowBlurRadius = 24f
    private var mOverlayGlowSmooth = true
    private var mOverlayGlowFilter: BlurMaskFilter? = null
    private var mOverlayGlowFilterInner: BlurMaskFilter? = null
    private var mOverlayStyle = VisualizerStyle.BARS
    private var mOverlayPaddingPx = 0
    private var mEmulateHdrOpacity = 0f
    private val mHdrPaint = Paint().apply { color = Color.BLACK }

    private val mOverlayGlowPathTop = Path()
    private val mOverlayGlowPathBottom = Path()

    private var mOverlayBarCount = 16
    private var mSmoothedOverlayTop = FloatArray(16)
    private var mSmoothedOverlayBottom = FloatArray(16)

    // --- Lens Properties ---
    private var mLensEnabled = false
    private var mLensRadiusPx = 40f
    private var mLensWidthPx = 0f
    private var mLensXPos = 180f
    private var mLensYPos = 24f
    private var mLensBarWidthPx = 3f
    private var mLensMaxHeightPx = 20f
    private var mLensBarCount = 24
    private var mLensSensitivity = 1.0f
    private var mLensColor = Color.WHITE
    private var mLensOpacity = 1.0f
    private var mLensGlowBlurRadius = 24f
    private var mLensGlowSmooth = true
    private var mLensGlowFilter: BlurMaskFilter? = null
    private var mLensGlowFilterInner: BlurMaskFilter? = null
    private var mLensStyle = VisualizerStyle.BARS

    private var mSmoothedLensMagnitudes = FloatArray(0)
    private var mLensGlowPoints = Array(0) { FloatArray(2) }

    // --- Common ---
    private var mRoundedBarsEnabled = false
    private var mScreenOn = true

    // --- Gradient Properties ---
    private var mVisualizerColorType = "solid"
    private var mActiveGradientColors = intArrayOf(Color.WHITE)
    private var mGradientSpinToBeat = true
    private var mGradientSmoothness = 0.7f
    private var mGradientPhase = 0f

    init {
        fitsSystemWindows = false
        systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun setGradientProperties(colorType: String, colors: IntArray?, spinToBeat: Boolean, smoothness: Float, phase: Float) {
        this.mVisualizerColorType = colorType
        if (colors != null && colors.isNotEmpty()) {
            this.mActiveGradientColors = colors
        }
        this.mGradientSpinToBeat = spinToBeat
        this.mGradientSmoothness = smoothness
        this.mGradientPhase = phase
        invalidate()
    }

    fun calculateGradientColor(positionNormalized: Float, defaultColor: Int): Int {
        if ("gradient" != mVisualizerColorType || mActiveGradientColors.isEmpty()) {
            return defaultColor
        }
        if (mActiveGradientColors.size == 1) {
            return mActiveGradientColors[0]
        }

        var pos = (positionNormalized + mGradientPhase) % 1.0f
        if (pos < 0f) pos += 1.0f

        val numColors = mActiveGradientColors.size
        val scaledPos = pos * (numColors - 1)
        val index1 = scaledPos.toInt()
        val index2 = minOf(index1 + 1, numColors - 1)
        val fraction = scaledPos - index1

        if (mGradientSmoothness <= 0.01f) {
            return if (fraction < 0.5f) mActiveGradientColors[index1] else mActiveGradientColors[index2]
        }

        var blendFraction = fraction
        if (mGradientSmoothness > 0.5f) {
            val factor = (mGradientSmoothness - 0.5f) * 2.0f
            val cosBlend = (0.5 - 0.5 * cos(fraction * Math.PI)).toFloat()
            blendFraction = fraction * (1f - factor) + cosBlend * factor
        }

        val c1 = mActiveGradientColors[index1]
        val c2 = mActiveGradientColors[index2]

        val a1 = Color.alpha(c1); val r1 = Color.red(c1); val g1 = Color.green(c1); val b1 = Color.blue(c1)
        val a2 = Color.alpha(c2); val r2 = Color.red(c2); val g2 = Color.green(c2); val b2 = Color.blue(c2)

        val a = (a1 + (a2 - a1) * blendFraction).toInt()
        val r = (r1 + (r2 - r1) * blendFraction).toInt()
        val g = (g1 + (g2 - g1) * blendFraction).toInt()
        val b = (b1 + (b2 - b1) * blendFraction).toInt()

        return Color.argb(a, r, g, b)
    }

    private fun getShiftedGradientColors(): IntArray {
        if (mActiveGradientColors.isEmpty()) {
            return intArrayOf(Color.WHITE, Color.WHITE)
        }
        val num = mActiveGradientColors.size
        val result = IntArray(num + 1)
        for (i in 0..num) {
            val t = i.toFloat() / num
            result[i] = calculateGradientColor(t, Color.WHITE)
        }
        return result
    }

    fun setRoundedBarsEnabled(enabled: Boolean) {
        this.mRoundedBarsEnabled = enabled
        invalidate()
    }

    fun setEdgeProperties(
        enabled: Boolean, thicknessPx: Int, sensitivity: Float, horizCount: Int, vertCount: Int,
        radiusPx: Float, topEnabled: Boolean, bottomEnabled: Boolean, color: Int,
        opacity: Float, glowRadius: Float, style: VisualizerStyle, glowSmooth: Boolean
    ) {
        this.mEdgeEnabled = enabled
        this.mEdgeThicknessPx = thicknessPx
        this.mEdgeSensitivity = sensitivity
        if (this.mEdgeBarCountHoriz != horizCount || this.mEdgeBarCountVert != vertCount || mSmoothedEdgeTop.isEmpty()) {
            this.mEdgeBarCountHoriz = horizCount
            this.mEdgeBarCountVert = vertCount
            this.mSmoothedEdgeTop = FloatArray(horizCount)
            this.mSmoothedEdgeBottom = FloatArray(horizCount)
            this.mSmoothedEdgeLeft = FloatArray(vertCount)
            this.mSmoothedEdgeRight = FloatArray(vertCount)
            val totalBars = (horizCount + vertCount) * 2
            this.mEdgeGlowPoints = Array(totalBars) { FloatArray(2) }
        }
        this.mEdgeCornerRadiusPx = radiusPx
        this.mEdgeTopEnabled = topEnabled
        this.mEdgeBottomEnabled = bottomEnabled
        this.mEdgeColor = color
        this.mEdgeOpacity = opacity
        this.mEdgeGlowSmooth = glowSmooth
        if (this.mEdgeGlowBlurRadius != glowRadius || mEdgeGlowFilter == null) {
            this.mEdgeGlowBlurRadius = glowRadius
            if (glowRadius > 0f) {
                this.mEdgeGlowFilter = BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.NORMAL)
                this.mEdgeGlowFilterInner = BlurMaskFilter(maxOf(1f, glowRadius * 0.7f), BlurMaskFilter.Blur.NORMAL)
            } else {
                this.mEdgeGlowFilter = null
                this.mEdgeGlowFilterInner = null
            }
        }
        this.mEdgeStyle = style
        invalidate()
    }

    fun setOverlayProperties(
        enabled: Boolean, widthPx: Int, topHeightPx: Int, bottomHeightPx: Int, yOffsetPx: Int,
        topSensitivity: Float, bottomSensitivity: Float, topEnabled: Boolean, bottomEnabled: Boolean,
        color: Int, opacity: Float, glowRadius: Float, style: VisualizerStyle, paddingPx: Int,
        emulateHdrOpacity: Float, glowSmooth: Boolean, barCount: Int
    ) {
        this.mOverlayEnabled = enabled
        this.mOverlayWidthPx = widthPx
        this.mOverlayHeightTopPx = topHeightPx
        this.mOverlayHeightBottomPx = bottomHeightPx
        this.mOverlayYOffsetPx = yOffsetPx
        this.mOverlaySensitivityTop = topSensitivity
        this.mOverlaySensitivityBottom = bottomSensitivity
        this.mOverlayTopEnabled = topEnabled
        this.mOverlayBottomEnabled = bottomEnabled
        this.mOverlayColor = color
        this.mOverlayOpacity = opacity
        this.mOverlayGlowSmooth = glowSmooth
        if (this.mOverlayBarCount != barCount || mSmoothedOverlayTop.size != barCount) {
            this.mOverlayBarCount = barCount
            this.mSmoothedOverlayTop = FloatArray(barCount)
            this.mSmoothedOverlayBottom = FloatArray(barCount)
        }
        if (this.mOverlayGlowBlurRadius != glowRadius || mOverlayGlowFilter == null) {
            this.mOverlayGlowBlurRadius = glowRadius
            if (glowRadius > 0f) {
                this.mOverlayGlowFilter = BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.NORMAL)
                this.mOverlayGlowFilterInner = BlurMaskFilter(maxOf(1f, glowRadius * 0.7f), BlurMaskFilter.Blur.NORMAL)
            } else {
                this.mOverlayGlowFilter = null
                this.mOverlayGlowFilterInner = null
            }
        }
        this.mOverlayStyle = style
        this.mOverlayPaddingPx = paddingPx
        this.mEmulateHdrOpacity = emulateHdrOpacity
        invalidate()
    }

    fun setLensProperties(
        enabled: Boolean, radiusPx: Float, widthPx: Float, xPos: Float, yPos: Float, barWidthPx: Float,
        maxHeightPx: Float, barCount: Int, sensitivity: Float, color: Int, opacity: Float,
        glowRadius: Float, style: VisualizerStyle, glowSmooth: Boolean
    ) {
        this.mLensEnabled = enabled
        this.mLensRadiusPx = radiusPx
        this.mLensWidthPx = widthPx
        this.mLensXPos = xPos
        this.mLensYPos = yPos
        this.mLensBarWidthPx = barWidthPx
        this.mLensMaxHeightPx = maxHeightPx
        if (this.mLensBarCount != barCount || mSmoothedLensMagnitudes.isEmpty()) {
            this.mLensBarCount = barCount
            this.mSmoothedLensMagnitudes = FloatArray(barCount)
            this.mLensGlowPoints = Array(barCount) { FloatArray(2) }
        }
        this.mLensSensitivity = sensitivity
        this.mLensColor = color
        this.mLensOpacity = opacity
        this.mLensGlowSmooth = glowSmooth
        if (this.mLensGlowBlurRadius != glowRadius || mLensGlowFilter == null) {
            this.mLensGlowBlurRadius = glowRadius
            if (glowRadius > 0f) {
                this.mLensGlowFilter = BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.NORMAL)
                this.mLensGlowFilterInner = BlurMaskFilter(maxOf(1f, glowRadius * 0.65f), BlurMaskFilter.Blur.NORMAL)
            } else {
                this.mLensGlowFilter = null
                this.mLensGlowFilterInner = null
            }
        }
        this.mLensStyle = style
        if (!isRenderingPaused()) invalidate()
    }

    fun setScreenOn(screenOn: Boolean) {
        val wasPaused = isRenderingPaused()
        this.mScreenOn = screenOn
        if (wasPaused && !isRenderingPaused()) {
            postInvalidateOnAnimation()
        }
    }

    fun isRenderingPaused(): Boolean {
        if (!mScreenOn) return true
        if (!isScreenInteractive()) return true
        if (visibility != VISIBLE) return true
        if (windowVisibility != VISIBLE) return true
        if (alpha < 0.01f) return true
        if (!mEdgeEnabled && !mOverlayEnabled && !mLensEnabled) return true
        return false
    }

    private fun isScreenInteractive(): Boolean {
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm == null || pm.isInteractive
        } catch (_: Exception) {
            true
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (!isRenderingPaused()) {
            postInvalidateOnAnimation()
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (!isRenderingPaused()) {
            postInvalidateOnAnimation()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!isRenderingPaused()) {
            postInvalidateOnAnimation()
        }
    }

    fun updateMagnitudes(fftraw: IntArray?) {
        if (isRenderingPaused()) return
        if (fftraw == null || fftraw.isEmpty()) return
        this.mFftRaw = fftraw
        val focusBins = (fftraw.size * 0.75f).toInt()

        if (mEdgeEnabled) {
            for (i in 0 until mEdgeBarCountHoriz) {
                val center = (mEdgeBarCountHoriz - 1) / 2.0f
                val normDist = abs(i - center) / (mEdgeBarCountHoriz / 2f)
                val binIdx = (normDist.toDouble().pow(1.5) * focusBins).toInt()
                val valFft = fftraw[minOf(fftraw.size - 1, binIdx)] / 4095f
                val current = valFft * mEdgeSensitivity
                mSmoothedEdgeTop[i] = if (current > mSmoothedEdgeTop[i]) mSmoothedEdgeTop[i] * 0.4f + current * 0.6f else mSmoothedEdgeTop[i] * 0.7f + current * 0.3f
                mSmoothedEdgeBottom[i] = mSmoothedEdgeTop[i]
            }
            for (i in 0 until mEdgeBarCountVert) {
                val normPosR = 1.0f - (i.toFloat() / (mEdgeBarCountVert - 1))
                val binIdxR = (normPosR.toDouble().pow(1.5) * focusBins).toInt()
                val currentR = (fftraw[minOf(fftraw.size - 1, binIdxR)] / 4095f) * mEdgeSensitivity
                mSmoothedEdgeRight[i] = if (currentR > mSmoothedEdgeRight[i]) mSmoothedEdgeRight[i] * 0.4f + currentR * 0.6f else mSmoothedEdgeRight[i] * 0.7f + currentR * 0.3f

                val normPosL = i.toFloat() / (mEdgeBarCountVert - 1)
                val binIdxL = (normPosL.toDouble().pow(1.5) * focusBins).toInt()
                val currentL = (fftraw[minOf(fftraw.size - 1, binIdxL)] / 4095f) * mEdgeSensitivity
                mSmoothedEdgeLeft[i] = if (currentL > mSmoothedEdgeLeft[i]) mSmoothedEdgeLeft[i] * 0.4f + currentL * 0.6f else mSmoothedEdgeLeft[i] * 0.7f + currentL * 0.3f
            }
        }

        if (mOverlayEnabled) {
            val halfBars = mOverlayBarCount / 2
            for (k in 0 until halfBars) {
                val t = k.toFloat() / halfBars
                val startBin = (t.toDouble().pow(1.5) * focusBins).toInt()
                var endBin = (((k + 1).toFloat() / halfBars).toDouble().pow(1.5) * focusBins).toInt()
                if (endBin <= startBin) endBin = startBin + 1
                var maxInBar = 0
                for (j in startBin until endBin.coerceAtMost(fftraw.size)) {
                    if (fftraw[j] > maxInBar) maxInBar = fftraw[j]
                }
                val valFft = maxInBar / 4095f

                val leftIdx = (halfBars - 1) - k
                val rightIdx = halfBars + k

                if (mOverlayTopEnabled) {
                    val curT = valFft * mOverlaySensitivityTop
                    mSmoothedOverlayTop[leftIdx] = if (curT > mSmoothedOverlayTop[leftIdx]) mSmoothedOverlayTop[leftIdx] * 0.4f + curT * 0.6f else mSmoothedOverlayTop[leftIdx] * 0.7f + curT * 0.3f
                    mSmoothedOverlayTop[rightIdx] = mSmoothedOverlayTop[leftIdx]
                }
                if (mOverlayBottomEnabled) {
                    val curB = valFft * mOverlaySensitivityBottom
                    mSmoothedOverlayBottom[leftIdx] = if (curB > mSmoothedOverlayBottom[leftIdx]) mSmoothedOverlayBottom[leftIdx] * 0.4f + curB * 0.6f else mSmoothedOverlayBottom[leftIdx] * 0.7f + curB * 0.3f
                    mSmoothedOverlayBottom[rightIdx] = mSmoothedOverlayBottom[leftIdx]
                }
            }
        }

        if (mLensEnabled) {
            for (i in 0 until mLensBarCount) {
                val t = i.toFloat() / mLensBarCount
                val startBin = (t.toDouble().pow(1.5) * focusBins).toInt()
                var endBin = (((i + 1).toFloat() / mLensBarCount).toDouble().pow(1.5) * focusBins).toInt()
                if (endBin <= startBin) endBin = startBin + 1
                var maxVal = 0
                for (j in startBin until endBin.coerceAtMost(fftraw.size)) {
                    if (fftraw[j] > maxVal) maxVal = fftraw[j]
                }
                val current = (maxVal / 4095f) * mLensSensitivity
                mSmoothedLensMagnitudes[i] = if (current > mSmoothedLensMagnitudes[i]) mSmoothedLensMagnitudes[i] * 0.4f + current * 0.6f else mSmoothedLensMagnitudes[i] * 0.8f + current * 0.2f
            }
        }

        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (isRenderingPaused()) return
        if (mFftRaw == null) return

        if (mEmulateHdrOpacity > 0.001f) {
            mHdrPaint.alpha = (255 * mEmulateHdrOpacity).toInt()
            canvas.drawPaint(mHdrPaint)
        }

        if (mEdgeEnabled) drawEdge(canvas)
        if (mOverlayEnabled) drawOverlay(canvas)
        if (mLensEnabled) drawLens(canvas)
    }

    private fun drawEdge(canvas: Canvas) {
        if (mEdgeThicknessPx <= 0) return
        val w = width
        val h = height
        val r = mEdgeCornerRadiusPx

        mEdgePath.reset()
        mEdgePath.moveTo(r, 0f)
        mEdgePath.lineTo(w - r, 0f)
        mArcRect.set(w - 2 * r, 0f, w.toFloat(), 2 * r)
        mEdgePath.arcTo(mArcRect, -90f, 90f, false)
        mEdgePath.lineTo(w.toFloat(), h - r)
        mArcRect.set(w - 2 * r, h - 2 * r, w.toFloat(), h.toFloat())
        mEdgePath.arcTo(mArcRect, 0f, 90f, false)
        mEdgePath.lineTo(r, h.toFloat())
        mArcRect.set(0f, h - 2 * r, 2 * r, h.toFloat())
        mEdgePath.arcTo(mArcRect, 90f, 90f, false)
        mEdgePath.lineTo(0f, r)
        mArcRect.set(0f, 0f, 2 * r, 2 * r)
        mEdgePath.arcTo(mArcRect, 180f, 90f, false)
        mEdgePath.close()

        mPathMeasure.setPath(mEdgePath, false)
        val totalLength = mPathMeasure.length
        val horizLen = w - 2 * r
        val vertLen = h - 2 * r
        val arcLen = (Math.PI * r / 2.0).toFloat()

        val totalBars = (mEdgeBarCountHoriz + mEdgeBarCountVert) * 2
        val step = totalLength / totalBars
        val barThickness = maxOf(1f, step * 0.8f)

        if (mEdgeStyle == VisualizerStyle.GLOW) {
            if ("gradient" == mVisualizerColorType) {
                mGlowPaint.shader = SweepGradient(w / 2f, h / 2f, getShiftedGradientColors(), null)
            } else {
                mGlowPaint.shader = null
                mGlowPaint.color = mEdgeColor
            }
            mGlowPaint.alpha = (255 * mEdgeOpacity).toInt()
            mGlowPaint.style = Paint.Style.FILL
            mGlowPaint.maskFilter = mEdgeGlowFilter

            if (mEdgeGlowPoints.size != totalBars) {
                mEdgeGlowPoints = Array(totalBars) { FloatArray(2) }
            }

            for (i in 0 until totalBars) {
                val dist = i * step + step / 2f
                mPathMeasure.getPosTan(dist, mPos, mTan)
                if (!isEdgeSegmentEnabled(dist, horizLen, vertLen, arcLen)) {
                    mEdgeGlowPoints[i][0] = mPos[0]
                    mEdgeGlowPoints[i][1] = mPos[1]
                    continue
                }
                val valFft = sampleEdgeMagnitudeAt(dist, horizLen, vertLen, arcLen)
                val barHeight = maxOf(1f, minOf(valFft * mEdgeThicknessPx, mEdgeThicknessPx.toFloat()))
                mEdgeGlowPoints[i][0] = mPos[0] + (-mTan[1]) * barHeight
                mEdgeGlowPoints[i][1] = mPos[1] + mTan[0] * barHeight
            }

            mEdgeGlowPath.reset()
            mEdgeGlowPath.fillType = Path.FillType.EVEN_ODD
            mEdgeGlowPath.addPath(mEdgePath)

            if (mEdgeGlowSmooth) {
                val startX = (mEdgeGlowPoints[totalBars - 1][0] + mEdgeGlowPoints[0][0]) / 2f
                val startY = (mEdgeGlowPoints[totalBars - 1][1] + mEdgeGlowPoints[0][1]) / 2f
                mEdgeGlowPath.moveTo(startX, startY)
                for (i in 0 until totalBars) {
                    val nextIdx = (i + 1) % totalBars
                    val midX = (mEdgeGlowPoints[i][0] + mEdgeGlowPoints[nextIdx][0]) / 2f
                    val midY = (mEdgeGlowPoints[i][1] + mEdgeGlowPoints[nextIdx][1]) / 2f
                    mEdgeGlowPath.quadTo(mEdgeGlowPoints[i][0], mEdgeGlowPoints[i][1], midX, midY)
                }
                mEdgeGlowPath.close()
            } else {
                mEdgeGlowPath.moveTo(mEdgeGlowPoints[0][0], mEdgeGlowPoints[0][1])
                for (i in 1 until totalBars) {
                    mEdgeGlowPath.lineTo(mEdgeGlowPoints[i][0], mEdgeGlowPoints[i][1])
                }
                mEdgeGlowPath.close()
            }
            canvas.drawPath(mEdgeGlowPath, mGlowPaint)
            return
        }

        mPaint.maskFilter = null
        mPaint.style = Paint.Style.FILL

        for (i in 0 until totalBars) {
            val dist = i * step + step / 2f
            if (!isEdgeSegmentEnabled(dist, horizLen, vertLen, arcLen)) continue
            mPathMeasure.getPosTan(dist, mPos, mTan)
            val valFft = sampleEdgeMagnitudeAt(dist, horizLen, vertLen, arcLen)
            val barHeight = maxOf(1f, minOf(valFft * mEdgeThicknessPx, mEdgeThicknessPx.toFloat()))

            val t = i.toFloat() / totalBars
            mPaint.color = calculateGradientColor(t, mEdgeColor)
            mPaint.alpha = (255 * mEdgeOpacity).toInt()

            canvas.save()
            canvas.translate(mPos[0], mPos[1])
            val angle = Math.toDegrees(atan2(mTan[1].toDouble(), mTan[0].toDouble())).toFloat()
            canvas.rotate(angle + 90)
            val cornerRadius = if (mEdgeStyle == VisualizerStyle.ROUNDED_BARS || mRoundedBarsEnabled) barThickness / 2f else 0f

            canvas.drawRoundRect(0f, -barThickness / 2f, barHeight, barThickness / 2f, cornerRadius, cornerRadius, mPaint)
            canvas.restore()
        }
    }

    private fun isEdgeSegmentEnabled(dist: Float, horizLen: Float, vertLen: Float, arcLen: Float): Boolean {
        if (dist < horizLen) return mEdgeTopEnabled
        if (dist < horizLen + arcLen + vertLen + arcLen) return true
        if (dist < 2 * horizLen + 2 * arcLen + vertLen) return mEdgeBottomEnabled
        return true
    }

    private fun sampleEdgeMagnitudeAt(dist: Float, horizLen: Float, vertLen: Float, arcLen: Float): Float {
        if (dist < horizLen) return mSmoothedEdgeTop[minOf((dist / horizLen * mEdgeBarCountHoriz).toInt(), mEdgeBarCountHoriz - 1)]
        if (dist < horizLen + arcLen) return mSmoothedEdgeTop[mEdgeBarCountHoriz - 1] * (1 - (dist - horizLen) / arcLen) + mSmoothedEdgeRight[0] * ((dist - horizLen) / arcLen)
        if (dist < horizLen + arcLen + vertLen) return mSmoothedEdgeRight[minOf(((dist - (horizLen + arcLen)) / vertLen * mEdgeBarCountVert).toInt(), mEdgeBarCountVert - 1)]
        if (dist < horizLen + 2 * arcLen + vertLen) return mSmoothedEdgeRight[mEdgeBarCountVert - 1] * (1 - (dist - (horizLen + arcLen + vertLen)) / arcLen) + mSmoothedEdgeBottom[0] * ((dist - (horizLen + arcLen + vertLen)) / arcLen)
        if (dist < 2 * horizLen + 2 * arcLen + vertLen) return mSmoothedEdgeBottom[minOf(((dist - (horizLen + 2 * arcLen + vertLen)) / horizLen * mEdgeBarCountHoriz).toInt(), mEdgeBarCountHoriz - 1)]
        if (dist < 2 * horizLen + 3 * arcLen + vertLen) return mSmoothedEdgeBottom[mEdgeBarCountHoriz - 1] * (1 - (dist - (2 * horizLen + 2 * arcLen + vertLen)) / arcLen) + mSmoothedEdgeLeft[0] * ((dist - (2 * horizLen + 2 * arcLen + vertLen)) / arcLen)
        if (dist < 2 * horizLen + 3 * arcLen + 2 * vertLen) return mSmoothedEdgeLeft[minOf(((dist - (2 * horizLen + 3 * arcLen + vertLen)) / vertLen * mEdgeBarCountVert).toInt(), mEdgeBarCountVert - 1)]
        return mSmoothedEdgeLeft[mEdgeBarCountVert - 1] * (1 - (dist - (2 * horizLen + 3 * arcLen + 2 * vertLen)) / arcLen) + mSmoothedEdgeTop[0] * ((dist - (2 * horizLen + 3 * arcLen + 2 * vertLen)) / arcLen)
    }

    private fun drawOverlay(canvas: Canvas) {
        val w = width
        val h = height
        val barWidth = (mOverlayWidthPx - 2 * mOverlayPaddingPx).toFloat() / mOverlayBarCount
        val centerX = w / 2f
        val startX = centerX - mOverlayWidthPx / 2f + mOverlayPaddingPx
        val baselineY = h - mOverlayYOffsetPx - (if (mOverlayBottomEnabled) mOverlayHeightBottomPx else 0) - mOverlayPaddingPx
        val cornerRadius = if (mOverlayStyle == VisualizerStyle.ROUNDED_BARS || mRoundedBarsEnabled) barWidth / 2f else 2f

        if (mOverlayStyle == VisualizerStyle.GLOW) {
            val lastX = startX + mOverlayBarCount * barWidth
            if ("gradient" == mVisualizerColorType) {
                mGlowPaint.shader = LinearGradient(startX, 0f, lastX, 0f, getShiftedGradientColors(), null, Shader.TileMode.CLAMP)
            } else {
                mGlowPaint.shader = null
                mGlowPaint.color = mOverlayColor
            }
            mGlowPaint.alpha = (200 * mOverlayOpacity).toInt()
            mGlowPaint.style = Paint.Style.FILL_AND_STROKE
            mGlowPaint.strokeWidth = maxOf(2f, barWidth * 0.4f)
            mGlowPaint.strokeJoin = Paint.Join.ROUND
            mGlowPaint.strokeCap = Paint.Cap.ROUND
            mGlowPaint.maskFilter = mOverlayGlowFilter

            if (mOverlayTopEnabled) {
                mOverlayGlowPathTop.reset()
                mOverlayGlowPathTop.moveTo(startX, baselineY)

                if (mOverlayGlowSmooth) {
                    var prevX = startX
                    var prevY = baselineY
                    for (i in 0 until mOverlayBarCount) {
                        val x = startX + (i + 0.5f) * barWidth
                        val hT = maxOf(1.0f, minOf(mSmoothedOverlayTop[i] * mOverlayHeightTopPx, mOverlayHeightTopPx.toFloat()))
                        val y = baselineY - hT
                        val midX = (prevX + x) / 2f
                        val midY = (prevY + y) / 2f
                        mOverlayGlowPathTop.quadTo(prevX, prevY, midX, midY)
                        prevX = x
                        prevY = y
                    }
                    val midX = (prevX + lastX) / 2f
                    val midY = (prevY + baselineY) / 2f
                    mOverlayGlowPathTop.quadTo(prevX, prevY, midX, midY)
                    mOverlayGlowPathTop.lineTo(lastX, baselineY)
                } else {
                    for (i in 0 until mOverlayBarCount) {
                        val x = startX + (i + 0.5f) * barWidth
                        val hT = maxOf(1.0f, minOf(mSmoothedOverlayTop[i] * mOverlayHeightTopPx, mOverlayHeightTopPx.toFloat()))
                        val y = baselineY - hT
                        mOverlayGlowPathTop.lineTo(x, y)
                    }
                    mOverlayGlowPathTop.lineTo(lastX, baselineY)
                }
                mOverlayGlowPathTop.close()
                canvas.drawPath(mOverlayGlowPathTop, mGlowPaint)
            }

            if (mOverlayBottomEnabled) {
                mOverlayGlowPathBottom.reset()
                mOverlayGlowPathBottom.moveTo(startX, baselineY)

                if (mOverlayGlowSmooth) {
                    var prevX = startX
                    var prevY = baselineY
                    for (i in 0 until mOverlayBarCount) {
                        val x = startX + (i + 0.5f) * barWidth
                        val hB = maxOf(1.0f, minOf(mSmoothedOverlayBottom[i] * mOverlayHeightBottomPx, mOverlayHeightBottomPx.toFloat()))
                        val y = baselineY + hB
                        val midX = (prevX + x) / 2f
                        val midY = (prevY + y) / 2f
                        mOverlayGlowPathBottom.quadTo(prevX, prevY, midX, midY)
                        prevX = x
                        prevY = y
                    }
                    val midX = (prevX + lastX) / 2f
                    val midY = (prevY + baselineY) / 2f
                    mOverlayGlowPathBottom.quadTo(prevX, prevY, midX, midY)
                    mOverlayGlowPathBottom.lineTo(lastX, baselineY)
                } else {
                    for (i in 0 until mOverlayBarCount) {
                        val x = startX + (i + 0.5f) * barWidth
                        val hB = maxOf(1.0f, minOf(mSmoothedOverlayBottom[i] * mOverlayHeightBottomPx, mOverlayHeightBottomPx.toFloat()))
                        val y = baselineY + hB
                        mOverlayGlowPathBottom.lineTo(x, y)
                    }
                    mOverlayGlowPathBottom.lineTo(lastX, baselineY)
                }
                mOverlayGlowPathBottom.close()
                canvas.drawPath(mOverlayGlowPathBottom, mGlowPaint)
            }
            return
        }

        mPaint.maskFilter = null
        mPaint.style = Paint.Style.FILL

        for (i in 0 until mOverlayBarCount) {
            val left = startX + i * barWidth + 1.5f
            val right = startX + (i + 1) * barWidth - 1.5f
            val t = i.toFloat() / mOverlayBarCount
            mPaint.color = calculateGradientColor(t, mOverlayColor)
            mPaint.alpha = (255 * mOverlayOpacity).toInt()
            if (mOverlayTopEnabled) {
                val hT = maxOf(1.0f, minOf(mSmoothedOverlayTop[i] * mOverlayHeightTopPx, mOverlayHeightTopPx.toFloat()))
                canvas.drawRoundRect(left, baselineY - hT, right, baselineY, cornerRadius, cornerRadius, mPaint)
            }
            if (mOverlayBottomEnabled) {
                val hB = maxOf(1.0f, minOf(mSmoothedOverlayBottom[i] * mOverlayHeightBottomPx, mOverlayHeightBottomPx.toFloat()))
                canvas.drawRoundRect(left, baselineY, right, baselineY + hB, cornerRadius, cornerRadius, mPaint)
            }
        }
    }

    private fun drawLens(canvas: Canvas) {
        val count = mSmoothedLensMagnitudes.size
        if (count == 0) return

        val canvasW = width
        val canvasH = height
        if (canvasW <= 0 || canvasH <= 0) return

        var rotation = Surface.ROTATION_0
        val display = display
        if (display != null) {
            rotation = display.rotation
        } else {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            if (wm?.defaultDisplay != null) {
                rotation = wm.defaultDisplay.rotation
            }
        }

        val w0: Float
        val h0: Float
        if (rotation == Surface.ROTATION_0 || rotation == Surface.ROTATION_180) {
            w0 = canvasW.toFloat()
            h0 = canvasH.toFloat()
        } else {
            w0 = canvasH.toFloat()
            h0 = canvasW.toFloat()
        }

        val centerX: Float
        val centerY: Float
        val rotationDegrees: Float
        when (rotation) {
            Surface.ROTATION_90 -> {
                centerX = mLensYPos
                centerY = w0 - mLensXPos
                rotationDegrees = -90f
            }
            Surface.ROTATION_180 -> {
                centerX = w0 - mLensXPos
                centerY = h0 - mLensYPos
                rotationDegrees = 180f
            }
            Surface.ROTATION_270 -> {
                centerX = h0 - mLensYPos
                centerY = mLensXPos
                rotationDegrees = 90f
            }
            else -> {
                centerX = mLensXPos
                centerY = mLensYPos
                rotationDegrees = 0f
            }
        }

        mLensPath.reset()
        if (mLensWidthPx <= 0.1f) {
            mLensPath.addCircle(0f, 0f, mLensRadiusPx, Path.Direction.CW)
        } else {
            val w = mLensWidthPx
            val r = mLensRadiusPx
            val left = -w / 2f
            val right = w / 2f
            mLensPath.moveTo(left, -r)
            mLensPath.lineTo(right, -r)
            mArcRect.set(right - r, -r, right + r, r)
            mLensPath.arcTo(mArcRect, -90f, 180f, false)
            mLensPath.lineTo(left, r)
            mArcRect.set(left - r, -r, left + r, r)
            mLensPath.arcTo(mArcRect, 90f, 180f, false)
            mLensPath.close()
        }

        mPathMeasure.setPath(mLensPath, false)
        val totalLength = mPathMeasure.length
        val step = totalLength / count

        if (mLensStyle == VisualizerStyle.GLOW) {
            if ("gradient" == mVisualizerColorType) {
                mGlowPaint.shader = SweepGradient(0f, 0f, getShiftedGradientColors(), null)
            } else {
                mGlowPaint.shader = null
                mGlowPaint.color = mLensColor
            }
            mGlowPaint.alpha = (255 * mLensOpacity).toInt()
            mGlowPaint.style = Paint.Style.FILL
            mGlowPaint.maskFilter = mLensGlowFilter

            if (mLensGlowPoints.size != count) {
                mLensGlowPoints = Array(count) { FloatArray(2) }
            }

            for (i in 0 until count) {
                val angle = (i * 2.0 * Math.PI / count)
                val radius = mLensRadiusPx + (mSmoothedLensMagnitudes[i] * mLensMaxHeightPx * 2.5f)
                mLensGlowPoints[i][0] = (cos(angle) * radius).toFloat()
                mLensGlowPoints[i][1] = (sin(angle) * radius).toFloat()
            }

            mLensGlowPath.reset()
            if (mLensGlowSmooth) {
                val startX = (mLensGlowPoints[count - 1][0] + mLensGlowPoints[0][0]) / 2f
                val startY = (mLensGlowPoints[count - 1][1] + mLensGlowPoints[0][1]) / 2f
                mLensGlowPath.moveTo(startX, startY)
                for (i in 0 until count) {
                    val nextIdx = (i + 1) % count
                    val midX = (mLensGlowPoints[i][0] + mLensGlowPoints[nextIdx][0]) / 2f
                    val midY = (mLensGlowPoints[i][1] + mLensGlowPoints[nextIdx][1]) / 2f
                    mLensGlowPath.quadTo(mLensGlowPoints[i][0], mLensGlowPoints[i][1], midX, midY)
                }
                mLensGlowPath.close()
            } else {
                mLensGlowPath.moveTo(mLensGlowPoints[0][0], mLensGlowPoints[0][1])
                for (i in 1 until count) {
                    mLensGlowPath.lineTo(mLensGlowPoints[i][0], mLensGlowPoints[i][1])
                }
                mLensGlowPath.close()
            }

            canvas.save()
            canvas.translate(centerX, centerY)
            if (rotationDegrees != 0f) {
                canvas.rotate(rotationDegrees)
            }
            canvas.drawPath(mLensGlowPath, mGlowPaint)
            canvas.restore()
            return
        }

        mPaint.strokeWidth = mLensBarWidthPx
        mPaint.strokeCap = if (mLensStyle == VisualizerStyle.ROUNDED_BARS || mRoundedBarsEnabled) Paint.Cap.ROUND else Paint.Cap.BUTT
        mPaint.maskFilter = null
        mPaint.style = Paint.Style.FILL

        canvas.save()
        canvas.translate(centerX, centerY)
        if (rotationDegrees != 0f) {
            canvas.rotate(rotationDegrees)
        }

        for (i in 0 until count) {
            val dist = i * step
            mPathMeasure.getPosTan(dist, mPos, mTan)
            val barLen = mSmoothedLensMagnitudes[i] * mLensMaxHeightPx

            val t = i.toFloat() / count
            mPaint.color = calculateGradientColor(t, mLensColor)
            mPaint.alpha = (255 * mLensOpacity).toInt()

            canvas.save()
            canvas.translate(mPos[0], mPos[1])
            val angle = Math.toDegrees(atan2(mTan[1].toDouble(), mTan[0].toDouble())).toFloat()
            canvas.rotate(angle - 90)

            canvas.drawLine(0f, 0f, barLen, 0f, mPaint)
            canvas.restore()
        }

        canvas.restore()
    }
}
