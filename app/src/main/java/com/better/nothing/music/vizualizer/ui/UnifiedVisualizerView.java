package com.better.nothing.music.vizualizer.ui;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.os.PowerManager;
import android.view.Display;
import android.view.Surface;
import android.view.View;
import android.view.WindowManager;

import java.util.Arrays;

public class UnifiedVisualizerView extends View {
    private int[] mFftRaw;
    private final Paint mPaint = new Paint();
    private final Paint mGlowPaint = new Paint();
    private final Paint mGlowPaintInner = new Paint();
    private float mDensity;

    // --- Edge Properties ---
    private boolean mEdgeEnabled = false;
    private int mEdgeThicknessPx = 0;
    private float mEdgeSensitivity = 1.0f;
    private int mEdgeBarCountHoriz = 20;
    private int mEdgeBarCountVert = 40;
    private float mEdgeCornerRadiusPx = 0f;
    private boolean mEdgeTopEnabled = true;
    private boolean mEdgeBottomEnabled = true;
    private int mEdgeColor = Color.WHITE;
    private float mEdgeOpacity = 1.0f;
    private float mEdgeGlowBlurRadius = 24f;
    private boolean mEdgeGlowSmooth = true;
    private BlurMaskFilter mEdgeGlowFilter;
    private BlurMaskFilter mEdgeGlowFilterInner;
    private VisualizerStyle mEdgeStyle = VisualizerStyle.BARS;

    private float[] mSmoothedEdgeTop = new float[0];
    private float[] mSmoothedEdgeBottom = new float[0];
    private float[] mSmoothedEdgeLeft = new float[0];
    private float[] mSmoothedEdgeRight = new float[0];
    private float[][] mEdgeGlowPoints = new float[0][2];

    private final Path mEdgePath = new Path();
    private final Path mEdgeGlowPath = new Path();
    private final Path mLensPath = new Path();
    private final Path mLensGlowPath = new Path();
    private final PathMeasure mPathMeasure = new PathMeasure();
    private final float[] mPos = new float[2];
    private final float[] mTan = new float[2];
    private final RectF mArcRect = new RectF();

    // --- Overlay (Navbar) Properties ---
    private boolean mOverlayEnabled = false;
    private int mOverlayWidthPx = 0;
    private int mOverlayHeightTopPx = 0;
    private int mOverlayHeightBottomPx = 0;
    private int mOverlayYOffsetPx = 0;
    private float mOverlaySensitivityTop = 1.0f;
    private float mOverlaySensitivityBottom = 1.0f;
    private boolean mOverlayTopEnabled = true;
    private boolean mOverlayBottomEnabled = false;
    private int mOverlayColor = Color.WHITE;
    private float mOverlayOpacity = 1.0f;
    private float mOverlayGlowBlurRadius = 24f;
    private boolean mOverlayGlowSmooth = true;
    private BlurMaskFilter mOverlayGlowFilter;
    private BlurMaskFilter mOverlayGlowFilterInner;
    private VisualizerStyle mOverlayStyle = VisualizerStyle.BARS;
    private int mOverlayPaddingPx = 0;
    private float mEmulateHdrOpacity = 0f;
    private final Paint mHdrPaint = new Paint();

    private final Path mOverlayGlowPathTop = new Path();
    private final Path mOverlayGlowPathBottom = new Path();

    private int mOverlayBarCount = 16;
    private float[] mSmoothedOverlayTop = new float[16];
    private float[] mSmoothedOverlayBottom = new float[16];

    // --- Lens Properties ---
    private boolean mLensEnabled = false;
    private float mLensRadiusPx = 40f;
    private float mLensWidthPx = 0f;
    private float mLensXPos = 180f;
    private float mLensYPos = 24f;
    private float mLensBarWidthPx = 3f;
    private float mLensMaxHeightPx = 20f;
    private int mLensBarCount = 24;
    private float mLensSensitivity = 1.0f;
    private int mLensColor = Color.WHITE;
    private float mLensOpacity = 1.0f;
    private float mLensGlowBlurRadius = 24f;
    private boolean mLensGlowSmooth = true;
    private BlurMaskFilter mLensGlowFilter;
    private BlurMaskFilter mLensGlowFilterInner;
    private VisualizerStyle mLensStyle = VisualizerStyle.BARS;

    private float[] mSmoothedLensMagnitudes = new float[0];
    private float[][] mLensGlowPoints = new float[0][2];

    // --- Common ---
    private boolean mRoundedBarsEnabled = false;
    private boolean mScreenOn = true;

    // --- Gradient Properties ---
    private String mVisualizerColorType = "solid";
    private int[] mOverlayGradientColors = new int[] { Color.WHITE };
    private int[] mEdgeGradientColors = new int[] { Color.WHITE };
    private int[] mLensGradientColors = new int[] { Color.WHITE };
    private boolean mGradientSpinToBeat = true;
    private float mGradientSmoothness = 0.7f;
    private float mGradientPhase = 0f;

    public void setGradientProperties(
            String colorType,
            int[] overlayColors,
            int[] edgeColors,
            int[] lensColors,
            boolean spinToBeat,
            float smoothness,
            float phase) {
        this.mVisualizerColorType = colorType;
        if (overlayColors != null && overlayColors.length > 0) {
            this.mOverlayGradientColors = overlayColors;
        }
        if (edgeColors != null && edgeColors.length > 0) {
            this.mEdgeGradientColors = edgeColors;
        }
        if (lensColors != null && lensColors.length > 0) {
            this.mLensGradientColors = lensColors;
        }
        this.mGradientSpinToBeat = spinToBeat;
        this.mGradientSmoothness = smoothness;
        this.mGradientPhase = phase;
        invalidate();
    }

    private boolean usesGradientColors() {
        return "gradient".equals(mVisualizerColorType) || "album_art".equals(mVisualizerColorType);
    }

    public int calculateGradientColor(float positionNormalized, int defaultColor, int[] gradientColors) {
        if (!("gradient".equals(mVisualizerColorType) || "album_art".equals(mVisualizerColorType))
                || gradientColors == null || gradientColors.length == 0) {
            return defaultColor;
        }
        if (gradientColors.length == 1) {
            return gradientColors[0];
        }

        float pos = (positionNormalized + mGradientPhase) % 1.0f;
        if (pos < 0f) pos += 1.0f;

        int numColors = gradientColors.length;
        float scaledPos = pos * (numColors - 1);
        int index1 = (int) Math.floor(scaledPos);
        int index2 = Math.min(index1 + 1, numColors - 1);
        float fraction = scaledPos - index1;

        if (mGradientSmoothness <= 0.01f) {
            return fraction < 0.5f ? gradientColors[index1] : gradientColors[index2];
        }

        float blendFraction = fraction;
        if (mGradientSmoothness > 0.5f) {
            float factor = (mGradientSmoothness - 0.5f) * 2.0f;
            float cosBlend = (float) (0.5 - 0.5 * Math.cos(fraction * Math.PI));
            blendFraction = fraction * (1f - factor) + cosBlend * factor;
        }

        int c1 = gradientColors[index1];
        int c2 = gradientColors[index2];

        int a1 = Color.alpha(c1), r1 = Color.red(c1), g1 = Color.green(c1), b1 = Color.blue(c1);
        int a2 = Color.alpha(c2), r2 = Color.red(c2), g2 = Color.green(c2), b2 = Color.blue(c2);

        int a = (int) (a1 + (a2 - a1) * blendFraction);
        int r = (int) (r1 + (r2 - r1) * blendFraction);
        int g = (int) (g1 + (g2 - g1) * blendFraction);
        int b = (int) (b1 + (b2 - b1) * blendFraction);

        return Color.argb(a, r, g, b);
    }

    private int calculateConicGradientColor(
            float x, float y, float centerX, float centerY, int defaultColor, int[] gradientColors) {
        if (gradientColors == null || gradientColors.length == 0) return defaultColor;

        float angle = (float) Math.atan2(y - centerY, x - centerX);
        float position = angle / (float) (2.0 * Math.PI);
        if (position < 0f) position += 1f;

        float scaledPosition = position * (gradientColors.length - 1);
        int index1 = (int) Math.floor(scaledPosition);
        int index2 = Math.min(index1 + 1, gradientColors.length - 1);
        float fraction = scaledPosition - index1;
        int color1 = gradientColors[index1];
        int color2 = gradientColors[index2];

        return Color.argb(
                (int) (Color.alpha(color1) + (Color.alpha(color2) - Color.alpha(color1)) * fraction),
                (int) (Color.red(color1) + (Color.red(color2) - Color.red(color1)) * fraction),
                (int) (Color.green(color1) + (Color.green(color2) - Color.green(color1)) * fraction),
                (int) (Color.blue(color1) + (Color.blue(color2) - Color.blue(color1)) * fraction)
        );
    }

    private int[] getShiftedGradientColors(int[] gradientColors) {
        if (gradientColors == null || gradientColors.length == 0) {
            return new int[] { Color.WHITE, Color.WHITE };
        }
        int num = gradientColors.length;
        int[] result = new int[num + 1];
        for (int i = 0; i <= num; i++) {
            float t = (float) i / num;
            result[i] = calculateGradientColor(t, Color.WHITE, gradientColors);
        }
        return result;
    }

    public UnifiedVisualizerView(Context context) {
        super(context);
        mDensity = getResources().getDisplayMetrics().density;
        mPaint.setAntiAlias(true);
        mGlowPaint.setAntiAlias(true);
        mGlowPaintInner.setAntiAlias(true);
        mHdrPaint.setColor(Color.BLACK);
        
        setFitsSystemWindows(false);
        setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        );
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    // --- Setters ---
    public void setRoundedBarsEnabled(boolean enabled) { this.mRoundedBarsEnabled = enabled; invalidate(); }

    public void setEdgeProperties(boolean enabled, int thicknessPx, float sensitivity, int horizCount, int vertCount, 
                                  float radiusPx, boolean topEnabled, boolean bottomEnabled, int color, 
                                  float opacity, float glowRadius, VisualizerStyle style, boolean glowSmooth) {
        this.mEdgeEnabled = enabled;
        this.mEdgeThicknessPx = thicknessPx;
        this.mEdgeSensitivity = sensitivity;
        if (this.mEdgeBarCountHoriz != horizCount || this.mEdgeBarCountVert != vertCount || mSmoothedEdgeTop.length == 0) {
            this.mEdgeBarCountHoriz = horizCount;
            this.mEdgeBarCountVert = vertCount;
            this.mSmoothedEdgeTop = new float[horizCount];
            this.mSmoothedEdgeBottom = new float[horizCount];
            this.mSmoothedEdgeLeft = new float[vertCount];
            this.mSmoothedEdgeRight = new float[vertCount];
            int totalBars = (horizCount + vertCount) * 2;
            this.mEdgeGlowPoints = new float[totalBars][2];
        }
        this.mEdgeCornerRadiusPx = radiusPx;
        this.mEdgeTopEnabled = topEnabled;
        this.mEdgeBottomEnabled = bottomEnabled;
        this.mEdgeColor = color;
        this.mEdgeOpacity = opacity;
        this.mEdgeGlowSmooth = glowSmooth;
        if (this.mEdgeGlowBlurRadius != glowRadius || mEdgeGlowFilter == null) {
            this.mEdgeGlowBlurRadius = glowRadius;
            if (glowRadius > 0f) {
                this.mEdgeGlowFilter = new BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.NORMAL);
                this.mEdgeGlowFilterInner = new BlurMaskFilter(Math.max(1f, glowRadius * 0.7f), BlurMaskFilter.Blur.NORMAL);
            } else {
                this.mEdgeGlowFilter = null;
                this.mEdgeGlowFilterInner = null;
            }
        }
        this.mEdgeStyle = style;
        invalidate();
    }

    public void setOverlayProperties(boolean enabled, int widthPx, int topHeightPx, int bottomHeightPx, int yOffsetPx,
                                     float topSensitivity, float bottomSensitivity, boolean topEnabled, boolean bottomEnabled,
                                     int color, float opacity, float glowRadius, VisualizerStyle style, int paddingPx,
                                     float emulateHdrOpacity, boolean glowSmooth, int barCount) {
        this.mOverlayEnabled = enabled;
        this.mOverlayWidthPx = widthPx;
        this.mOverlayHeightTopPx = topHeightPx;
        this.mOverlayHeightBottomPx = bottomHeightPx;
        this.mOverlayYOffsetPx = yOffsetPx;
        this.mOverlaySensitivityTop = topSensitivity;
        this.mOverlaySensitivityBottom = bottomSensitivity;
        this.mOverlayTopEnabled = topEnabled;
        this.mOverlayBottomEnabled = bottomEnabled;
        this.mOverlayColor = color;
        this.mOverlayOpacity = opacity;
        this.mOverlayGlowSmooth = glowSmooth;
        if (this.mOverlayBarCount != barCount || mSmoothedOverlayTop.length != barCount) {
            this.mOverlayBarCount = barCount;
            this.mSmoothedOverlayTop = new float[barCount];
            this.mSmoothedOverlayBottom = new float[barCount];
        }
        if (this.mOverlayGlowBlurRadius != glowRadius || mOverlayGlowFilter == null) {
            this.mOverlayGlowBlurRadius = glowRadius;
            if (glowRadius > 0f) {
                this.mOverlayGlowFilter = new BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.NORMAL);
                this.mOverlayGlowFilterInner = new BlurMaskFilter(Math.max(1f, glowRadius * 0.7f), BlurMaskFilter.Blur.NORMAL);
            } else {
                this.mOverlayGlowFilter = null;
                this.mOverlayGlowFilterInner = null;
            }
        }
        this.mOverlayStyle = style;
        this.mOverlayPaddingPx = paddingPx;
        this.mEmulateHdrOpacity = emulateHdrOpacity;
        invalidate();
    }

    public void setLensProperties(boolean enabled, float radiusPx, float widthPx, float xPos, float yPos, float barWidthPx,
                                  float maxHeightPx, int barCount, float sensitivity, int color, float opacity,
                                  float glowRadius, VisualizerStyle style, boolean glowSmooth) {
        this.mLensEnabled = enabled;
        this.mLensRadiusPx = radiusPx;
        this.mLensWidthPx = widthPx;
        this.mLensXPos = xPos;
        this.mLensYPos = yPos;
        this.mLensBarWidthPx = barWidthPx;
        this.mLensMaxHeightPx = maxHeightPx;
        if (this.mLensBarCount != barCount || mSmoothedLensMagnitudes.length == 0) {
            this.mLensBarCount = barCount;
            this.mSmoothedLensMagnitudes = new float[barCount];
            this.mLensGlowPoints = new float[barCount][2];
        }
        this.mLensSensitivity = sensitivity;
        this.mLensColor = color;
        this.mLensOpacity = opacity;
        this.mLensGlowSmooth = glowSmooth;
        if (this.mLensGlowBlurRadius != glowRadius || mLensGlowFilter == null) {
            this.mLensGlowBlurRadius = glowRadius;
            if (glowRadius > 0f) {
                this.mLensGlowFilter = new BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.NORMAL);
                this.mLensGlowFilterInner = new BlurMaskFilter(Math.max(1f, glowRadius * 0.65f), BlurMaskFilter.Blur.NORMAL);
            } else {
                this.mLensGlowFilter = null;
                this.mLensGlowFilterInner = null;
            }
        }
        this.mLensStyle = style;
        if (!isRenderingPaused()) invalidate();
    }

    public void setScreenOn(boolean screenOn) {
        boolean wasPaused = isRenderingPaused();
        this.mScreenOn = screenOn;
        if (wasPaused && !isRenderingPaused()) {
            postInvalidateOnAnimation();
        }
    }

    public boolean isRenderingPaused() {
        if (!mScreenOn) return true;
        if (!isScreenInteractive()) return true;
        if (getVisibility() != VISIBLE) return true;
        if (getWindowVisibility() != VISIBLE) return true;
        if (getAlpha() < 0.01f) return true;
        if (!mEdgeEnabled && !mOverlayEnabled && !mLensEnabled) return true;
        return false;
    }

    private boolean isScreenInteractive() {
        try {
            PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
            return pm == null || pm.isInteractive();
        } catch (Exception e) {
            return true;
        }
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (!isRenderingPaused()) {
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (!isRenderingPaused()) {
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!isRenderingPaused()) {
            postInvalidateOnAnimation();
        }
    }

    public void updateMagnitudes(int[] fftraw) {
        if (isRenderingPaused()) return;
        if (fftraw == null || fftraw.length == 0) return;
        this.mFftRaw = fftraw;
        int focusBins = (int)(fftraw.length * 0.75f);

        // Update Edge smoothing
        if (mEdgeEnabled) {
            for (int i = 0; i < mEdgeBarCountHoriz; i++) {
                float center = (mEdgeBarCountHoriz - 1) / 2.0f;
                float normDist = Math.abs(i - center) / (mEdgeBarCountHoriz / 2f);
                int binIdx = (int) (Math.pow(normDist, 1.5) * focusBins);
                float val = fftraw[Math.min(fftraw.length - 1, binIdx)] / 4095f;
                float current = val * mEdgeSensitivity;
                mSmoothedEdgeTop[i] = (current > mSmoothedEdgeTop[i]) ? (mSmoothedEdgeTop[i] * 0.4f + current * 0.6f) : (mSmoothedEdgeTop[i] * 0.7f + current * 0.3f);
                mSmoothedEdgeBottom[i] = mSmoothedEdgeTop[i];
            }
            for (int i = 0; i < mEdgeBarCountVert; i++) {
                float normPosR = 1.0f - ((float) i / (mEdgeBarCountVert - 1));
                int binIdxR = (int) (Math.pow(normPosR, 1.5) * focusBins);
                float currentR = (fftraw[Math.min(fftraw.length - 1, binIdxR)] / 4095f) * mEdgeSensitivity;
                mSmoothedEdgeRight[i] = (currentR > mSmoothedEdgeRight[i]) ? (mSmoothedEdgeRight[i] * 0.4f + currentR * 0.6f) : (mSmoothedEdgeRight[i] * 0.7f + currentR * 0.3f);

                float normPosL = (float) i / (mEdgeBarCountVert - 1);
                int binIdxL = (int) (Math.pow(normPosL, 1.5) * focusBins);
                float currentL = (fftraw[Math.min(fftraw.length - 1, binIdxL)] / 4095f) * mEdgeSensitivity;
                mSmoothedEdgeLeft[i] = (currentL > mSmoothedEdgeLeft[i]) ? (mSmoothedEdgeLeft[i] * 0.4f + currentL * 0.6f) : (mSmoothedEdgeLeft[i] * 0.7f + currentL * 0.3f);
            }
        }

        // Update Overlay smoothing (mirrored with bass at center)
        if (mOverlayEnabled) {
            int halfBars = mOverlayBarCount / 2;
            for (int k = 0; k < halfBars; k++) {
                float t = (float) k / halfBars;
                int startBin = (int) (Math.pow(t, 1.5) * focusBins);
                int endBin = (int) (Math.pow((float) (k + 1) / halfBars, 1.5) * focusBins);
                if (endBin <= startBin) endBin = startBin + 1;
                int maxInBar = 0;
                for (int j = startBin; j < endBin && j < fftraw.length; j++) if (fftraw[j] > maxInBar) maxInBar = fftraw[j];
                float val = maxInBar / 4095f;

                int leftIdx = (halfBars - 1) - k;
                int rightIdx = halfBars + k;

                if (mOverlayTopEnabled) {
                    float curT = val * mOverlaySensitivityTop;
                    mSmoothedOverlayTop[leftIdx] = (curT > mSmoothedOverlayTop[leftIdx]) ? (mSmoothedOverlayTop[leftIdx] * 0.4f + curT * 0.6f) : (mSmoothedOverlayTop[leftIdx] * 0.7f + curT * 0.3f);
                    mSmoothedOverlayTop[rightIdx] = mSmoothedOverlayTop[leftIdx];
                }
                if (mOverlayBottomEnabled) {
                    float curB = val * mOverlaySensitivityBottom;
                    mSmoothedOverlayBottom[leftIdx] = (curB > mSmoothedOverlayBottom[leftIdx]) ? (mSmoothedOverlayBottom[leftIdx] * 0.4f + curB * 0.6f) : (mSmoothedOverlayBottom[leftIdx] * 0.7f + curB * 0.3f);
                    mSmoothedOverlayBottom[rightIdx] = mSmoothedOverlayBottom[leftIdx];
                }
            }
        }

        // Update Lens smoothing
        if (mLensEnabled) {
            for (int i = 0; i < mLensBarCount; i++) {
                float t = (float) i / mLensBarCount;
                int startBin = (int) (Math.pow(t, 1.5) * focusBins);
                int endBin = (int) (Math.pow((float) (i + 1) / mLensBarCount, 1.5) * focusBins);
                if (endBin <= startBin) endBin = startBin + 1;
                int maxVal = 0;
                for (int j = startBin; j < endBin && j < fftraw.length; j++) if (fftraw[j] > maxVal) maxVal = fftraw[j];
                float current = (maxVal / 4095f) * mLensSensitivity;
                mSmoothedLensMagnitudes[i] = (current > mSmoothedLensMagnitudes[i]) ? (mSmoothedLensMagnitudes[i] * 0.4f + current * 0.6f) : (mSmoothedLensMagnitudes[i] * 0.8f + current * 0.2f);
            }
        }

        postInvalidateOnAnimation();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (isRenderingPaused()) return;
        if (mFftRaw == null) return;

        if (mEmulateHdrOpacity > 0.001f) {
            mHdrPaint.setAlpha((int) (255 * mEmulateHdrOpacity));
            canvas.drawPaint(mHdrPaint);
        }

        if (mEdgeEnabled) drawEdge(canvas);
        if (mOverlayEnabled) drawOverlay(canvas);
        if (mLensEnabled) drawLens(canvas);
    }

    private void drawEdge(Canvas canvas) {
        if (mEdgeThicknessPx <= 0) return;
        int w = getWidth();
        int h = getHeight();
        float r = mEdgeCornerRadiusPx;

        mEdgePath.reset();
        mEdgePath.moveTo(r, 0);
        mEdgePath.lineTo(w - r, 0);
        mArcRect.set(w - 2 * r, 0, w, 2 * r);
        mEdgePath.arcTo(mArcRect, -90, 90, false);
        mEdgePath.lineTo(w, h - r);
        mArcRect.set(w - 2 * r, h - 2 * r, w, h);
        mEdgePath.arcTo(mArcRect, 0, 90, false);
        mEdgePath.lineTo(r, h);
        mArcRect.set(0, h - 2 * r, 2 * r, h);
        mEdgePath.arcTo(mArcRect, 90, 90, false);
        mEdgePath.lineTo(0, r);
        mArcRect.set(0, 0, 2 * r, 2 * r);
        mEdgePath.arcTo(mArcRect, 180, 90, false);
        mEdgePath.close();

        mPathMeasure.setPath(mEdgePath, false);
        float totalLength = mPathMeasure.getLength();
        float horizLen = w - 2 * r;
        float vertLen = h - 2 * r;
        float arcLen = (float) (Math.PI * r / 2.0);

        int totalBars = (mEdgeBarCountHoriz + mEdgeBarCountVert) * 2;
        float step = totalLength / totalBars;
        float barThickness = Math.max(1f, step * 0.8f);

        if (mEdgeStyle == VisualizerStyle.GLOW) {
            if (usesGradientColors()) {
                mGlowPaint.setShader(new android.graphics.SweepGradient(w / 2f, h / 2f, getShiftedGradientColors(mEdgeGradientColors), null));
            } else {
                mGlowPaint.setShader(null);
                mGlowPaint.setColor(mEdgeColor);
            }
            mGlowPaint.setAlpha((int) (255 * mEdgeOpacity));
            mGlowPaint.setStyle(Paint.Style.FILL);
            mGlowPaint.setMaskFilter(mEdgeGlowFilter);

            if (mEdgeGlowPoints.length != totalBars) {
                mEdgeGlowPoints = new float[totalBars][2];
            }

            for (int i = 0; i < totalBars; i++) {
                float dist = i * step + step / 2f;
                mPathMeasure.getPosTan(dist, mPos, mTan);
                if (!isEdgeSegmentEnabled(dist, horizLen, vertLen, arcLen)) {
                    mEdgeGlowPoints[i][0] = mPos[0];
                    mEdgeGlowPoints[i][1] = mPos[1];
                    continue;
                }
                float val = sampleEdgeMagnitudeAt(dist, horizLen, vertLen, arcLen);
                float barHeight = Math.max(1f, Math.min(val * mEdgeThicknessPx, mEdgeThicknessPx));
                mEdgeGlowPoints[i][0] = mPos[0] + (-mTan[1]) * barHeight;
                mEdgeGlowPoints[i][1] = mPos[1] + mTan[0] * barHeight;
            }

            mEdgeGlowPath.reset();
            mEdgeGlowPath.setFillType(Path.FillType.EVEN_ODD);
            mEdgeGlowPath.addPath(mEdgePath);

            if (mEdgeGlowSmooth) {
                float startX = (mEdgeGlowPoints[totalBars - 1][0] + mEdgeGlowPoints[0][0]) / 2f;
                float startY = (mEdgeGlowPoints[totalBars - 1][1] + mEdgeGlowPoints[0][1]) / 2f;
                mEdgeGlowPath.moveTo(startX, startY);
                for (int i = 0; i < totalBars; i++) {
                    int nextIdx = (i + 1) % totalBars;
                    float midX = (mEdgeGlowPoints[i][0] + mEdgeGlowPoints[nextIdx][0]) / 2f;
                    float midY = (mEdgeGlowPoints[i][1] + mEdgeGlowPoints[nextIdx][1]) / 2f;
                    mEdgeGlowPath.quadTo(mEdgeGlowPoints[i][0], mEdgeGlowPoints[i][1], midX, midY);
                }
                mEdgeGlowPath.close();
            } else {
                mEdgeGlowPath.moveTo(mEdgeGlowPoints[0][0], mEdgeGlowPoints[0][1]);
                for (int i = 1; i < totalBars; i++) {
                    mEdgeGlowPath.lineTo(mEdgeGlowPoints[i][0], mEdgeGlowPoints[i][1]);
                }
                mEdgeGlowPath.close();
            }
            canvas.drawPath(mEdgeGlowPath, mGlowPaint);
            return;
        }

        mPaint.setShader(null);
        mPaint.setMaskFilter(null);
        mPaint.setStyle(Paint.Style.FILL);
        int[] edgeGradientColors = usesGradientColors()
                ? getShiftedGradientColors(mEdgeGradientColors) : null;

        for (int i = 0; i < totalBars; i++) {
            float dist = i * step + step / 2f;
            if (!isEdgeSegmentEnabled(dist, horizLen, vertLen, arcLen)) continue;
            mPathMeasure.getPosTan(dist, mPos, mTan);
            float val = sampleEdgeMagnitudeAt(dist, horizLen, vertLen, arcLen);
            float barHeight = Math.max(1f, Math.min(val * mEdgeThicknessPx, mEdgeThicknessPx));
            
            mPaint.setColor(calculateConicGradientColor(
                    mPos[0], mPos[1], w / 2f, h / 2f, mEdgeColor, edgeGradientColors));
            mPaint.setAlpha((int) (255 * mEdgeOpacity));

            canvas.save();
            canvas.translate(mPos[0], mPos[1]);
            float angle = (float) Math.toDegrees(Math.atan2(mTan[1], mTan[0]));
            canvas.rotate(angle + 90);
            float cornerRadius = (mEdgeStyle == VisualizerStyle.ROUNDED_BARS || mRoundedBarsEnabled) ? barThickness / 2f : 0f;

            canvas.drawRoundRect(0, -barThickness / 2, barHeight, barThickness / 2, cornerRadius, cornerRadius, mPaint);
            canvas.restore();
        }
    }

    private boolean isEdgeSegmentEnabled(float dist, float horizLen, float vertLen, float arcLen) {
        if (dist < horizLen) return mEdgeTopEnabled;
        if (dist < horizLen + arcLen + vertLen + arcLen) return true;
        if (dist < 2 * horizLen + 2 * arcLen + vertLen) return mEdgeBottomEnabled;
        return true;
    }

    private float sampleEdgeMagnitudeAt(float dist, float horizLen, float vertLen, float arcLen) {
        if (dist < horizLen) return mSmoothedEdgeTop[Math.min((int) (dist / horizLen * mEdgeBarCountHoriz), mEdgeBarCountHoriz - 1)];
        if (dist < horizLen + arcLen) return mSmoothedEdgeTop[mEdgeBarCountHoriz - 1] * (1 - (dist - horizLen) / arcLen) + mSmoothedEdgeRight[0] * ((dist - horizLen) / arcLen);
        if (dist < horizLen + arcLen + vertLen) return mSmoothedEdgeRight[Math.min((int) ((dist - (horizLen + arcLen)) / vertLen * mEdgeBarCountVert), mEdgeBarCountVert - 1)];
        if (dist < horizLen + 2 * arcLen + vertLen) return mSmoothedEdgeRight[mEdgeBarCountVert - 1] * (1 - (dist - (horizLen + arcLen + vertLen)) / arcLen) + mSmoothedEdgeBottom[0] * ((dist - (horizLen + arcLen + vertLen)) / arcLen);
        if (dist < 2 * horizLen + 2 * arcLen + vertLen) return mSmoothedEdgeBottom[Math.min((int) ((dist - (horizLen + 2 * arcLen + vertLen)) / horizLen * mEdgeBarCountHoriz), mEdgeBarCountHoriz - 1)];
        if (dist < 2 * horizLen + 3 * arcLen + vertLen) return mSmoothedEdgeBottom[mEdgeBarCountHoriz - 1] * (1 - (dist - (2 * horizLen + 2 * arcLen + vertLen)) / arcLen) + mSmoothedEdgeLeft[0] * ((dist - (2 * horizLen + 2 * arcLen + vertLen)) / arcLen);
        if (dist < 2 * horizLen + 3 * arcLen + 2 * vertLen) return mSmoothedEdgeLeft[Math.min((int) ((dist - (2 * horizLen + 3 * arcLen + vertLen)) / vertLen * mEdgeBarCountVert), mEdgeBarCountVert - 1)];
        return mSmoothedEdgeLeft[mEdgeBarCountVert - 1] * (1 - (dist - (2 * horizLen + 3 * arcLen + 2 * vertLen)) / arcLen) + mSmoothedEdgeTop[0] * ((dist - (2 * horizLen + 3 * arcLen + 2 * vertLen)) / arcLen);
    }

    private void drawOverlay(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        float barWidth = (float) (mOverlayWidthPx - 2 * mOverlayPaddingPx) / mOverlayBarCount;
        float spacing = 1.5f;
        float centerX = w / 2f;
        float startX = centerX - mOverlayWidthPx / 2f + mOverlayPaddingPx;
        float baselineY = h - mOverlayYOffsetPx - (mOverlayBottomEnabled ? mOverlayHeightBottomPx : 0) - mOverlayPaddingPx;
        float cornerRadius = (mOverlayStyle == VisualizerStyle.ROUNDED_BARS || mRoundedBarsEnabled) ? barWidth / 2f : 2f;

        if (mOverlayStyle == VisualizerStyle.GLOW) {
            float lastX = startX + mOverlayBarCount * barWidth;
            if (usesGradientColors()) {
                mGlowPaint.setShader(new android.graphics.LinearGradient(startX, 0, lastX, 0, getShiftedGradientColors(mOverlayGradientColors), null, android.graphics.Shader.TileMode.CLAMP));
            } else {
                mGlowPaint.setShader(null);
                mGlowPaint.setColor(mOverlayColor);
            }
            mGlowPaint.setAlpha((int) (200 * mOverlayOpacity));
            mGlowPaint.setStyle(Paint.Style.FILL_AND_STROKE);
            mGlowPaint.setStrokeWidth(Math.max(2f, barWidth * 0.4f));
            mGlowPaint.setStrokeJoin(Paint.Join.ROUND);
            mGlowPaint.setStrokeCap(Paint.Cap.ROUND);
            mGlowPaint.setMaskFilter(mOverlayGlowFilter);

            if (mOverlayTopEnabled) {
                mOverlayGlowPathTop.reset();
                mOverlayGlowPathTop.moveTo(startX, baselineY);

                if (mOverlayGlowSmooth) {
                    float prevX = startX;
                    float prevY = baselineY;
                    for (int i = 0; i < mOverlayBarCount; i++) {
                        float x = startX + (i + 0.5f) * barWidth;
                        float hT = Math.max(1.0f, Math.min(mSmoothedOverlayTop[i] * mOverlayHeightTopPx, mOverlayHeightTopPx));
                        float y = baselineY - hT;
                        float midX = (prevX + x) / 2f;
                        float midY = (prevY + y) / 2f;
                        mOverlayGlowPathTop.quadTo(prevX, prevY, midX, midY);
                        prevX = x;
                        prevY = y;
                    }
                    float midX = (prevX + lastX) / 2f;
                    float midY = (prevY + baselineY) / 2f;
                    mOverlayGlowPathTop.quadTo(prevX, prevY, midX, midY);
                    mOverlayGlowPathTop.lineTo(lastX, baselineY);
                } else {
                    for (int i = 0; i < mOverlayBarCount; i++) {
                        float x = startX + (i + 0.5f) * barWidth;
                        float hT = Math.max(1.0f, Math.min(mSmoothedOverlayTop[i] * mOverlayHeightTopPx, mOverlayHeightTopPx));
                        float y = baselineY - hT;
                        mOverlayGlowPathTop.lineTo(x, y);
                    }
                    mOverlayGlowPathTop.lineTo(lastX, baselineY);
                }
                mOverlayGlowPathTop.close();
                canvas.drawPath(mOverlayGlowPathTop, mGlowPaint);
            }

            if (mOverlayBottomEnabled) {
                mOverlayGlowPathBottom.reset();
                mOverlayGlowPathBottom.moveTo(startX, baselineY);

                if (mOverlayGlowSmooth) {
                    float prevX = startX;
                    float prevY = baselineY;
                    for (int i = 0; i < mOverlayBarCount; i++) {
                        float x = startX + (i + 0.5f) * barWidth;
                        float hB = Math.max(1.0f, Math.min(mSmoothedOverlayBottom[i] * mOverlayHeightBottomPx, mOverlayHeightBottomPx));
                        float y = baselineY + hB;
                        float midX = (prevX + x) / 2f;
                        float midY = (prevY + y) / 2f;
                        mOverlayGlowPathBottom.quadTo(prevX, prevY, midX, midY);
                        prevX = x;
                        prevY = y;
                    }
                    float midX = (prevX + lastX) / 2f;
                    float midY = (prevY + baselineY) / 2f;
                    mOverlayGlowPathBottom.quadTo(prevX, prevY, midX, midY);
                    mOverlayGlowPathBottom.lineTo(lastX, baselineY);
                } else {
                    for (int i = 0; i < mOverlayBarCount; i++) {
                        float x = startX + (i + 0.5f) * barWidth;
                        float hB = Math.max(1.0f, Math.min(mSmoothedOverlayBottom[i] * mOverlayHeightBottomPx, mOverlayHeightBottomPx));
                        float y = baselineY + hB;
                        mOverlayGlowPathBottom.lineTo(x, y);
                    }
                    mOverlayGlowPathBottom.lineTo(lastX, baselineY);
                }
                mOverlayGlowPathBottom.close();
                canvas.drawPath(mOverlayGlowPathBottom, mGlowPaint);
            }
            return;
        }

        mPaint.setMaskFilter(null);
        mPaint.setStyle(Paint.Style.FILL);

        for (int i = 0; i < mOverlayBarCount; i++) {
            float left = startX + i * barWidth + spacing;
            float right = startX + (i + 1) * barWidth - spacing;
            float t = (float) i / mOverlayBarCount;
            mPaint.setColor(calculateGradientColor(t, mOverlayColor, mOverlayGradientColors));
            mPaint.setAlpha((int) (255 * mOverlayOpacity));
            if (mOverlayTopEnabled) {
                float hT = Math.max(1.0f, Math.min(mSmoothedOverlayTop[i] * mOverlayHeightTopPx, mOverlayHeightTopPx));
                canvas.drawRoundRect(left, baselineY - hT, right, baselineY, cornerRadius, cornerRadius, mPaint);
            }
            if (mOverlayBottomEnabled) {
                float hB = Math.max(1.0f, Math.min(mSmoothedOverlayBottom[i] * mOverlayHeightBottomPx, mOverlayHeightBottomPx));
                canvas.drawRoundRect(left, baselineY, right, baselineY + hB, cornerRadius, cornerRadius, mPaint);
            }
        }
    }

    private void drawLens(Canvas canvas) {
        int count = mSmoothedLensMagnitudes.length;
        if (count == 0) return;

        int canvasW = getWidth();
        int canvasH = getHeight();
        if (canvasW <= 0 || canvasH <= 0) return;

        int rotation = Surface.ROTATION_0;
        Display display = getDisplay();
        if (display != null) {
            rotation = display.getRotation();
        } else {
            WindowManager wm = (WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE);
            if (wm != null && wm.getDefaultDisplay() != null) {
                rotation = wm.getDefaultDisplay().getRotation();
            }
        }

        float w0, h0;
        if (rotation == Surface.ROTATION_0 || rotation == Surface.ROTATION_180) {
            w0 = canvasW;
            h0 = canvasH;
        } else {
            w0 = canvasH;
            h0 = canvasW;
        }

        float centerX, centerY, rotationDegrees;
        switch (rotation) {
            case Surface.ROTATION_90:
                centerX = mLensYPos;
                centerY = w0 - mLensXPos;
                rotationDegrees = -90f;
                break;
            case Surface.ROTATION_180:
                centerX = w0 - mLensXPos;
                centerY = h0 - mLensYPos;
                rotationDegrees = 180f;
                break;
            case Surface.ROTATION_270:
                centerX = h0 - mLensYPos;
                centerY = mLensXPos;
                rotationDegrees = 90f;
                break;
            case Surface.ROTATION_0:
            default:
                centerX = mLensXPos;
                centerY = mLensYPos;
                rotationDegrees = 0f;
                break;
        }

        mLensPath.reset();
        if (mLensWidthPx <= 0.1f) {
            mLensPath.addCircle(0, 0, mLensRadiusPx, Path.Direction.CW);
        } else {
            float w = mLensWidthPx;
            float r = mLensRadiusPx;
            float left = -w / 2f;
            float right = w / 2f;
            mLensPath.moveTo(left, -r);
            mLensPath.lineTo(right, -r);
            mArcRect.set(right - r, -r, right + r, r);
            mLensPath.arcTo(mArcRect, -90, 180, false);
            mLensPath.lineTo(left, r);
            mArcRect.set(left - r, -r, left + r, r);
            mLensPath.arcTo(mArcRect, 90, 180, false);
            mLensPath.close();
        }

        mPathMeasure.setPath(mLensPath, false);
        float totalLength = mPathMeasure.getLength();
        float step = totalLength / count;

        if (mLensStyle == VisualizerStyle.GLOW) {
            if (usesGradientColors()) {
                mGlowPaint.setShader(new android.graphics.SweepGradient(0, 0, getShiftedGradientColors(mLensGradientColors), null));
            } else {
                mGlowPaint.setShader(null);
                mGlowPaint.setColor(mLensColor);
            }
            mGlowPaint.setAlpha((int) (255 * mLensOpacity));
            mGlowPaint.setStyle(Paint.Style.FILL);
            mGlowPaint.setMaskFilter(mLensGlowFilter);

            if (mLensGlowPoints.length != count) {
                mLensGlowPoints = new float[count][2];
            }

            for (int i = 0; i < count; i++) {
                float angle = (float) (i * 2.0 * Math.PI / count);
                float radius = mLensRadiusPx + (mSmoothedLensMagnitudes[i] * mLensMaxHeightPx * 2.5f);
                mLensGlowPoints[i][0] = (float) (Math.cos(angle) * radius);
                mLensGlowPoints[i][1] = (float) (Math.sin(angle) * radius);
            }

            mLensGlowPath.reset();
            if (mLensGlowSmooth) {
                float startX = (mLensGlowPoints[count - 1][0] + mLensGlowPoints[0][0]) / 2f;
                float startY = (mLensGlowPoints[count - 1][1] + mLensGlowPoints[0][1]) / 2f;
                mLensGlowPath.moveTo(startX, startY);
                for (int i = 0; i < count; i++) {
                    int nextIdx = (i + 1) % count;
                    float midX = (mLensGlowPoints[i][0] + mLensGlowPoints[nextIdx][0]) / 2f;
                    float midY = (mLensGlowPoints[i][1] + mLensGlowPoints[nextIdx][1]) / 2f;
                    mLensGlowPath.quadTo(mLensGlowPoints[i][0], mLensGlowPoints[i][1], midX, midY);
                }
                mLensGlowPath.close();
            } else {
                mLensGlowPath.moveTo(mLensGlowPoints[0][0], mLensGlowPoints[0][1]);
                for (int i = 1; i < count; i++) {
                    mLensGlowPath.lineTo(mLensGlowPoints[i][0], mLensGlowPoints[i][1]);
                }
                mLensGlowPath.close();
            }

            canvas.save();
            canvas.translate(centerX, centerY);
            if (rotationDegrees != 0f) {
                canvas.rotate(rotationDegrees);
            }
            canvas.drawPath(mLensGlowPath, mGlowPaint);
            canvas.restore();
            return;
        }

        mPaint.setShader(null);
        mPaint.setStrokeWidth(mLensBarWidthPx);
        mPaint.setStrokeCap((mLensStyle == VisualizerStyle.ROUNDED_BARS || mRoundedBarsEnabled) ? Paint.Cap.ROUND : Paint.Cap.BUTT);
        mPaint.setMaskFilter(null);
        mPaint.setStyle(Paint.Style.FILL);
        int[] lensGradientColors = usesGradientColors()
                ? getShiftedGradientColors(mLensGradientColors) : null;

        canvas.save();
        canvas.translate(centerX, centerY);
        if (rotationDegrees != 0f) {
            canvas.rotate(rotationDegrees);
        }

        for (int i = 0; i < count; i++) {
            float dist = i * step;
            mPathMeasure.getPosTan(dist, mPos, mTan);
            float barLen = mSmoothedLensMagnitudes[i] * mLensMaxHeightPx;
            
            mPaint.setColor(calculateConicGradientColor(
                    mPos[0], mPos[1], 0f, 0f, mLensColor, lensGradientColors));
            mPaint.setAlpha((int) (255 * mLensOpacity));

            canvas.save();
            canvas.translate(mPos[0], mPos[1]);
            float angle = (float) Math.toDegrees(Math.atan2(mTan[1], mTan[0]));
            canvas.rotate(angle - 90);

            canvas.drawLine(0, 0, barLen, 0, mPaint);
            canvas.restore();
        }

        canvas.restore();
    }
}
