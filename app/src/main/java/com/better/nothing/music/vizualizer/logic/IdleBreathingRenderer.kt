package com.better.nothing.music.vizualizer.logic

import android.os.SystemClock
import com.better.nothing.music.vizualizer.model.DeviceProfile
import java.util.Arrays
import kotlin.math.abs
import kotlin.math.sin

class IdleBreathingRenderer(
    private var mDeviceType: Int,
    private var mEnabled: Boolean
) {
    private var mPattern = PATTERN_PULSE
    private var mBrightness = 0.4f
    private var mBackgroundBrightness = 0.02f
    private var mAnimationSpeed = 1f
    private var mSilenceStartTimeMs = 0L
    private var mLastFrameMs = 0L
    private var mBreathingEnvelope = 0f
    private var mAnimationTimeMs = 0f

    private var mStandaloneState = EMPTY_FLOATS
    private var mStandaloneColors = EMPTY_COLORS
    private var mPreparedDeviceType = DeviceProfile.DEVICE_UNKNOWN
    private var mPreparedZoneCount = -1
    private var mMatrixWidth = 0
    private var mMatrixHeight = 0
    private var mMatrixPeriod = 0f
    private var mMatrixPeriodReciprocal = 0f
    private var mZoneReciprocal = 0f

    private var mEffectiveIndices = IntArray(0)
    private var mMatrixRows = IntArray(0)
    private var mZonePositions = EMPTY_FLOATS
    private var mRainSpeeds = EMPTY_FLOATS
    private var mRainPeriods = EMPTY_FLOATS
    private var mRainPeriodReciprocals = EMPTY_FLOATS
    private var mRainPhases = EMPTY_FLOATS

    init {
        prepareZoneCount(DeviceProfile.getLedCount(mDeviceType))
    }

    fun setEnabled(enabled: Boolean) {
        mEnabled = enabled
        if (!enabled) mSilenceStartTimeMs = 0
    }

    fun setDeviceType(deviceType: Int) {
        if (mDeviceType == deviceType) return
        mDeviceType = deviceType
        prepareZoneCount(DeviceProfile.getLedCount(deviceType))
    }

    fun prepareZoneCount(zoneCount: Int) {
        val count = maxOf(0, zoneCount)
        if (mPreparedDeviceType == mDeviceType && mPreparedZoneCount == count) return

        mPreparedDeviceType = mDeviceType
        mPreparedZoneCount = count
        mMatrixWidth = DeviceProfile.getMatrixWidth(mDeviceType)
        mMatrixHeight = DeviceProfile.getMatrixHeight(mDeviceType)
        mMatrixPeriod = mMatrixHeight + 20f
        mMatrixPeriodReciprocal = if (mMatrixPeriod > 0f) 1f / mMatrixPeriod else 0f
        mZoneReciprocal = if (count > 0) 1f / count else 0f

        mEffectiveIndices = IntArray(count)
        mMatrixRows = IntArray(count)
        mZonePositions = FloatArray(count)
        mRainSpeeds = FloatArray(count)
        mRainPeriods = FloatArray(count)
        mRainPeriodReciprocals = FloatArray(count)
        mRainPhases = FloatArray(count)
        mStandaloneState = FloatArray(count)
        mStandaloneColors = IntArray(count)

        for (i in 0 until count) {
            var effectiveIndex = i
            if (mDeviceType == DeviceProfile.DEVICE_NP3A) {
                if (i in 20..30) {
                    effectiveIndex = i - 20
                } else if (i in 31..35) {
                    effectiveIndex = 11 + i - 31
                } else if (i <= 19) {
                    effectiveIndex = 16 + i
                }
            }

            mEffectiveIndices[i] = effectiveIndex
            mZonePositions[i] = effectiveIndex * mZoneReciprocal
            if (mMatrixWidth > 0) {
                val x = effectiveIndex % mMatrixWidth
                mMatrixRows[i] = effectiveIndex / mMatrixWidth
                var hash = abs(sin(x * 12.9898f + 7.23f) * 43758.5453f)
                hash -= hash.toInt().toFloat()
                mRainSpeeds[i] = 0.1f + hash * 0.2f
                mRainPhases[i] = hash * (mMatrixHeight + 20)
            } else {
                var hash = abs(sin(effectiveIndex * 43.123f + 9.87f) * 1234.56f)
                hash -= hash.toInt().toFloat()
                val period = 2500f + hash * 4500f
                mRainPeriods[i] = period
                mRainPeriodReciprocals[i] = 1f / period
                mRainPhases[i] = wrapPositive(hash * 10000f, period, mRainPeriodReciprocals[i])
            }
        }
    }

    fun start(nowMs: Long) {
        mEnabled = true
        mSilenceStartTimeMs = nowMs - BREATH_DELAY_MS - 1L
        mLastFrameMs = nowMs
        mBreathingEnvelope = 1f
        mAnimationTimeMs = 0f
    }

    fun setPattern(pattern: String) {
        mPattern = when (pattern) {
            "static" -> PATTERN_STATIC
            "pulse" -> PATTERN_PULSE
            "wave" -> PATTERN_WAVE
            "scanner" -> PATTERN_SCANNER
            "zebra" -> PATTERN_ZEBRA
            "heartbeat" -> PATTERN_HEARTBEAT
            "orbit" -> PATTERN_ORBIT
            "rain" -> PATTERN_RAIN
            else -> PATTERN_DEFAULT
        }
    }

    fun setBrightness(brightness: Float) {
        mBrightness = brightness
    }

    fun setBackgroundBrightness(brightness: Float) {
        mBackgroundBrightness = brightness
    }

    fun setAnimationSpeed(speed: Float) {
        mAnimationSpeed = maxOf(0.5f, minOf(2f, speed))
    }

    val isBreathing: Boolean
        get() = mEnabled && mBreathingEnvelope > 0.01f

    val isDeeplySilent: Boolean
        get() = mSilenceStartTimeMs > 0 && SystemClock.elapsedRealtime() - mSilenceStartTimeMs > BREATH_DELAY_MS

    fun reset() {
        mSilenceStartTimeMs = 0
        mLastFrameMs = 0
        mBreathingEnvelope = 0f
        mAnimationTimeMs = 0f
        resetRainPhases()
        Arrays.fill(mStandaloneState, 0f)
        Arrays.fill(mStandaloneColors, 0)
    }

    fun apply(state: FloatArray, alwaysOnZones: BooleanArray?, nowMs: Long, isSilent: Boolean) {
        val zoneCount = state.size
        if (zoneCount == 0) return
        if (mPreparedDeviceType != mDeviceType || mPreparedZoneCount != zoneCount) {
            throw IllegalStateException("Call prepareZoneCount before applying this zone count")
        }

        val deltaMs = if (mLastFrameMs > 0) nowMs - mLastFrameMs else 16L
        mLastFrameMs = nowMs
        val deltaTimeMs = maxOf(0L, deltaMs).toFloat() * mAnimationSpeed
        if (mPattern != PATTERN_STATIC) {
            mAnimationTimeMs = wrapPositive(
                mAnimationTimeMs + deltaTimeMs, ANIMATION_TIME_WRAP_MS, RECIPROCAL_WRAP
            )
        }
        if (isSilent) {
            if (mSilenceStartTimeMs == 0L) mSilenceStartTimeMs = nowMs
        } else {
            mSilenceStartTimeMs = 0
        }

        val silenceDurationMs = if (mSilenceStartTimeMs > 0) nowMs - mSilenceStartTimeMs else 0L
        val targetEnvelope = if (mEnabled && silenceDurationMs > BREATH_DELAY_MS) 1f else 0f
        if (mBreathingEnvelope < targetEnvelope) {
            mBreathingEnvelope += deltaTimeMs * RECIPROCAL_2500
            if (mBreathingEnvelope > targetEnvelope) mBreathingEnvelope = targetEnvelope
        } else if (mBreathingEnvelope > targetEnvelope) {
            mBreathingEnvelope -= deltaTimeMs * RECIPROCAL_300
            if (mBreathingEnvelope < targetEnvelope) mBreathingEnvelope = targetEnvelope
        }

        if (mBreathingEnvelope <= 0.01f) {
            if (mPattern == PATTERN_RAIN) advanceRainPhases(deltaTimeMs)
            return
        }

        if (mPattern == PATTERN_STATIC) {
            applyStatic(state, alwaysOnZones, zoneCount)
            return
        }

        val animationTimeMs = mAnimationTimeMs
        var frameTime = 0f
        var sharedValue = 0f
        var frameCenter = 0f
        when (mPattern) {
            PATTERN_PULSE -> {
                frameTime = cycleProgress(animationTimeMs, RECIPROCAL_3000)
                sharedValue = 0.5f + 0.5f * sin(TWO_PI * frameTime - PI * 0.5f)
            }
            PATTERN_WAVE -> frameTime = cycleProgress(animationTimeMs, RECIPROCAL_2000)
            PATTERN_SCANNER -> {
                frameTime = cycleProgress(animationTimeMs, RECIPROCAL_2500)
                frameCenter = 0.5f + 0.5f * sin(TWO_PI * frameTime)
            }
            PATTERN_ZEBRA -> {
                frameTime = cycleProgress(animationTimeMs, RECIPROCAL_1500)
                sharedValue = sin(TWO_PI * frameTime)
            }
            PATTERN_HEARTBEAT -> {
                frameTime = cycleProgress(animationTimeMs, RECIPROCAL_2000)
                if (frameTime < 0.12f) {
                    sharedValue = sin(PI * frameTime * RECIPROCAL_0_12)
                } else if (frameTime > 0.22f && frameTime < 0.34f) {
                    sharedValue = sin(PI * (frameTime - 0.22f) * RECIPROCAL_0_12) * 0.7f
                }
            }
            PATTERN_ORBIT -> {
                frameTime = cycleProgress(animationTimeMs, 0.00025f)
                frameCenter = 0.5f + 0.4f * sin(TWO_PI * frameTime)
            }
            PATTERN_DEFAULT -> frameTime = cycleProgress(animationTimeMs, RECIPROCAL_3000)
        }

        val breathingEnvelope = mBreathingEnvelope
        val backgroundBrightness = mBackgroundBrightness
        val brightnessRange = mBrightness - backgroundBrightness
        val hasFullAlwaysOnArray = alwaysOnZones != null && alwaysOnZones.size >= zoneCount

        if (alwaysOnZones == null) {
            applyZonesWithoutAlwaysOn(
                state, 0, zoneCount, mPattern, frameTime, frameCenter, sharedValue,
                breathingEnvelope, backgroundBrightness, brightnessRange, deltaTimeMs
            )
        } else if (hasFullAlwaysOnArray) {
            applyZonesWithAlwaysOn(
                state, 0, zoneCount, alwaysOnZones, mPattern, frameTime,
                frameCenter, sharedValue, breathingEnvelope, backgroundBrightness,
                brightnessRange, deltaTimeMs
            )
        } else {
            val alwaysOnCount = minOf(zoneCount, alwaysOnZones.size)
            applyZonesWithAlwaysOn(
                state, 0, alwaysOnCount, alwaysOnZones, mPattern,
                frameTime, frameCenter, sharedValue, breathingEnvelope,
                backgroundBrightness, brightnessRange, deltaTimeMs
            )
            applyZonesWithoutAlwaysOn(
                state, alwaysOnCount, zoneCount, mPattern, frameTime,
                frameCenter, sharedValue, breathingEnvelope, backgroundBrightness,
                brightnessRange, deltaTimeMs
            )
        }
    }

    private fun applyStatic(state: FloatArray, alwaysOnZones: BooleanArray?, zoneCount: Int) {
        val breathValue = mBrightness * mBreathingEnvelope
        if (alwaysOnZones == null) {
            for (i in 0 until zoneCount) {
                if (state[i] < breathValue) state[i] = breathValue
            }
            return
        }

        val alwaysOnCount = minOf(zoneCount, alwaysOnZones.size)
        val inverseBreathing = 1f - mBreathingEnvelope
        for (i in 0 until alwaysOnCount) {
            if (alwaysOnZones[i]) {
                state[i] = state[i] * inverseBreathing + breathValue * mBreathingEnvelope
            } else if (state[i] < breathValue) {
                state[i] = breathValue
            }
        }
        for (i in alwaysOnCount until zoneCount) {
            if (state[i] < breathValue) state[i] = breathValue
        }
    }

    private fun applyZonesWithoutAlwaysOn(
        state: FloatArray,
        start: Int,
        end: Int,
        pattern: Int,
        frameTime: Float,
        frameCenter: Float,
        sharedValue: Float,
        breathingEnvelope: Float,
        backgroundBrightness: Float,
        brightnessRange: Float,
        deltaTimeMs: Float
    ) {
        for (i in start until end) {
            val effectiveIndex = mEffectiveIndices[i]
            val position = mZonePositions[i]
            val intensity = getIntensity(
                pattern, effectiveIndex, i, position,
                frameTime, frameCenter, sharedValue, deltaTimeMs
            )
            val breathValue = (backgroundBrightness + intensity * brightnessRange) * breathingEnvelope
            if (state[i] < breathValue) state[i] = breathValue
        }
    }

    private fun applyZonesWithAlwaysOn(
        state: FloatArray,
        start: Int,
        end: Int,
        alwaysOnZones: BooleanArray,
        pattern: Int,
        frameTime: Float,
        frameCenter: Float,
        sharedValue: Float,
        breathingEnvelope: Float,
        backgroundBrightness: Float,
        brightnessRange: Float,
        deltaTimeMs: Float
    ) {
        val inverseBreathing = 1f - breathingEnvelope
        for (i in start until end) {
            val effectiveIndex = mEffectiveIndices[i]
            val position = mZonePositions[i]
            val intensity = getIntensity(
                pattern, effectiveIndex, i, position,
                frameTime, frameCenter, sharedValue, deltaTimeMs
            )
            val breathValue = (backgroundBrightness + intensity * brightnessRange) * breathingEnvelope

            if (alwaysOnZones[i]) {
                state[i] = state[i] * inverseBreathing + breathValue * breathingEnvelope
            } else if (state[i] < breathValue) {
                state[i] = breathValue
            }
        }
    }

    @JvmOverloads
    fun renderFrame(
        zoneCount: Int,
        maxBrightness: Int,
        nowMs: Long,
        fadeMultiplier: Float = 1f
    ): IntArray {
        if (zoneCount <= 0) return EMPTY_COLORS
        if (zoneCount != mPreparedZoneCount || mStandaloneState.size != zoneCount) {
            throw IllegalArgumentException("Call prepareZoneCount before rendering this zone count")
        }

        Arrays.fill(mStandaloneState, 0f)
        apply(mStandaloneState, null, nowMs, true)
        val brightnessScale = maxBrightness * fadeMultiplier
        for (i in 0 until zoneCount) {
            val brightness = Math.round(mStandaloneState[i] * brightnessScale)
            mStandaloneColors[i] = if (brightness < 0) 0 else minOf(4095, brightness)
        }
        return mStandaloneColors
    }

    private fun getIntensity(
        pattern: Int,
        effectiveIndex: Int,
        zoneSlot: Int,
        position: Float,
        frameTime: Float,
        frameCenter: Float,
        sharedValue: Float,
        deltaTimeMs: Float
    ): Float {
        return when (pattern) {
            PATTERN_STATIC -> 1f
            PATTERN_PULSE -> sharedValue
            PATTERN_WAVE -> 0.5f + 0.5f * sin(TWO_PI * (frameTime - position))
            PATTERN_SCANNER -> {
                val distance = abs(position - frameCenter)
                expNegative(distance * distance * 40f)
            }
            PATTERN_ZEBRA -> 0.5f + 0.5f * sin(TWO_PI * frameTime + effectiveIndex * PI)
            PATTERN_HEARTBEAT -> sharedValue
            PATTERN_ORBIT -> {
                var distance = abs(position - frameCenter)
                if (distance > 0.5f) distance = 1f - distance
                expNegative(distance * distance * 80f)
            }
            PATTERN_RAIN -> getRainIntensity(zoneSlot, deltaTimeMs)
            else -> 0.5f + 0.5f * sin(TWO_PI * (frameTime + effectiveIndex * 0.02f) - PI * 0.5f)
        }
    }

    private fun getRainIntensity(zoneSlot: Int, deltaTimeMs: Float): Float {
        advanceRainPhase(zoneSlot, deltaTimeMs)
        if (mMatrixWidth > 0) {
            val y = mMatrixRows[zoneSlot]
            val dropY = mRainPhases[zoneSlot]
            val distance = y - dropY
            if (distance <= 0f && distance > -8f) {
                val tail = (8f + distance) * 0.125f
                return tail * tail
            }
            return 0f
        }

        val rainTime = mRainPhases[zoneSlot] * mRainPeriodReciprocals[zoneSlot]
        if (rainTime >= 0.15f) return 0f
        val wave = sin(PI * rainTime * RECIPROCAL_0_15)
        return wave * wave * wave
    }

    private fun advanceRainPhases(deltaTimeMs: Float) {
        for (i in 0 until mPreparedZoneCount) {
            advanceRainPhase(i, deltaTimeMs)
        }
    }

    private fun advanceRainPhase(zoneSlot: Int, deltaTimeMs: Float) {
        if (mMatrixWidth > 0) {
            val phase = mRainPhases[zoneSlot] + deltaTimeMs * mRainSpeeds[zoneSlot] * 0.05f
            mRainPhases[zoneSlot] = wrapPositive(phase, mMatrixPeriod, mMatrixPeriodReciprocal)
        } else {
            val period = mRainPeriods[zoneSlot]
            val phase = mRainPhases[zoneSlot] + deltaTimeMs
            mRainPhases[zoneSlot] = wrapPositive(phase, period, mRainPeriodReciprocals[zoneSlot])
        }
    }

    private fun resetRainPhases() {
        if (mMatrixWidth > 0) {
            val matrixHeight = (mMatrixHeight + 20).toFloat()
            for (i in 0 until mPreparedZoneCount) {
                val hash = (mRainSpeeds[i] - 0.1f) * 5f
                mRainPhases[i] = hash * matrixHeight
            }
        } else {
            for (i in 0 until mPreparedZoneCount) {
                val hash = (mRainPeriods[i] - 2500f) * RECIPROCAL_4500
                val offset = hash * 10000f
                val period = mRainPeriods[i]
                mRainPhases[i] = wrapPositive(offset, period, mRainPeriodReciprocals[i])
            }
        }
    }

    companion object {
        private const val BREATH_DELAY_MS = 2500L
        private const val PATTERN_STATIC = 0
        private const val PATTERN_PULSE = 1
        private const val PATTERN_WAVE = 2
        private const val PATTERN_SCANNER = 3
        private const val PATTERN_ZEBRA = 4
        private const val PATTERN_HEARTBEAT = 5
        private const val PATTERN_ORBIT = 6
        private const val PATTERN_RAIN = 7
        private const val PATTERN_DEFAULT = 8

        private const val PI = 3.1415927f
        private const val TWO_PI = 6.2831855f
        private const val RECIPROCAL_3000 = 1f / 3000f
        private const val RECIPROCAL_2500 = 1f / 2500f
        private const val RECIPROCAL_2000 = 1f / 2000f
        private const val RECIPROCAL_1500 = 1f / 1500f
        private const val RECIPROCAL_300 = 1f / 300f
        private const val RECIPROCAL_0_12 = 1f / 0.12f
        private const val RECIPROCAL_0_15 = 1f / 0.15f
        private const val RECIPROCAL_4500 = 1f / 4500f
        private const val RECIPROCAL_WRAP = 1f / 60000f
        private const val ANIMATION_TIME_WRAP_MS = 60000f
        private val EMPTY_FLOATS = FloatArray(0)
        private val EMPTY_COLORS = IntArray(0)

        private fun cycleProgress(timeMs: Float, reciprocalPeriod: Float): Float {
            val cycles = timeMs * reciprocalPeriod
            return cycles - cycles.toInt()
        }

        private fun wrapPositive(value: Float, period: Float, reciprocalPeriod: Float): Float {
            var wrapped = value - (value * reciprocalPeriod).toInt() * period
            if (wrapped < 0f) wrapped += period
            if (wrapped >= period) wrapped -= period
            return wrapped
        }

        private fun expNegative(value: Float): Float {
            if (value <= 0f) return 1f
            if (value >= 80f) return 0f

            val x = value * (1f / 64f)
            val x2 = x * x
            var result = 1f - x + x2 * 0.5f - x2 * x * (1f / 6f) + x2 * x2 * (1f / 24f)
            result *= result
            result *= result
            result *= result
            result *= result
            result *= result
            result *= result
            return result
        }
    }
}
