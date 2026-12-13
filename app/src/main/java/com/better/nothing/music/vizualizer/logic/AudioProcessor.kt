package com.better.nothing.music.vizualizer.logic

import android.util.Log
import org.jtransforms.fft.DoubleFFT_1D
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Handles audio capture, FFT processing, and frequency analysis.
 * Features independent 3-band auto-gain and centralized raw/decayed FFT variables.
 */
class AudioProcessor {

    enum class SourceType {
        MIC,
        INTERNAL,
        VIZUALIZER,
        NETWORK,
        ROOT
    }

    enum class ReadMethod {
        MAX,
        MEAN,
        RMS
    }

    private var sampleRate = 44100
    private var fftSize = 0
    private val analysisWindow = 2048 // Fixed window for low latency
    private var hzPerBin = 0f

    private var mHighQualityAnalysis = false
    private var mHqBackgroundNoise = 1.0f
    private var mHqPunchiness = 1.0f

    private var ring: FloatArray? = null
    private var ringPosition = 0
    private var filled = 0

    private var mFftBuffer: DoubleArray? = null
    private var magnitude: FloatArray? = null
    private var hann: FloatArray? = null
    private var fft: DoubleFFT_1D? = null

    private val mRawFFT = IntArray(512)

    // 3-Band Auto-Gain State (Bass, Mids, Highs)
    private val mRunningMax = floatArrayOf(0.01f, 0.01f, 0.01f)
    private val mBandGain = floatArrayOf(1.0f, 1.0f, 1.0f)
    private var mManualGain = 4.0f

    init {
        updateFFTSize()
    }

    fun updateFFTSize() {
        updateFFTSize(44100)
    }

    fun setManualGain(gain: Float) {
        this.mManualGain = gain
    }

    @Synchronized
    fun setHighQualityAnalysis(enabled: Boolean) {
        if (this.mHighQualityAnalysis != enabled) {
            this.mHighQualityAnalysis = enabled
            updateFFTSize(this.sampleRate)
        }
    }

    @Synchronized
    fun setHqBackgroundNoise(noise: Float) {
        this.mHqBackgroundNoise = max(0.5f, min(2.0f, noise))
    }

    @Synchronized
    fun setHqPunchiness(punchiness: Float) {
        this.mHqPunchiness = max(0.5f, min(2.0f, punchiness))
    }

    @Synchronized
    fun updateFFTSize(sampleRate: Int) {
        var sr = sampleRate
        if (sr <= 0) sr = 44100
        val newFftSize = if (mHighQualityAnalysis) 8192 else 2048
        if (this.fftSize == newFftSize && this.fft != null && this.sampleRate == sr) return

        this.sampleRate = sr
        this.fftSize = newFftSize
        this.hzPerBin = sr.toFloat() / fftSize.toFloat()

        this.fft = DoubleFFT_1D(fftSize.toLong())
        this.mFftBuffer = DoubleArray(fftSize * 2)
        this.magnitude = FloatArray(fftSize / 2 + 1)

        this.hann = buildHannWindow(analysisWindow)

        this.ring = FloatArray(analysisWindow)
        this.ringPosition = 0
        this.filled = 0
    }

    @Synchronized
    fun resetMicState() {
        for (i in mRunningMax.indices) {
            mRunningMax[i] = 0.01f
            mBandGain[i] = 1.0f
        }
        val currentRing = ring
        if (currentRing != null) {
            for (i in currentRing.indices) currentRing[i] = 0f
        }
        ringPosition = 0
        filled = 0
    }

    fun processAudioFrame(
        hopBuffer: ShortArray?,
        sourceType: SourceType,
        decayFactor: Float
    ): AudioFrameResult? {
        return processAudioFrame(
            hopBuffer,
            hopBuffer?.size ?: 0,
            sourceType,
            decayFactor
        )
    }

    @Synchronized
    fun processAudioFrame(
        hopBuffer: ShortArray?,
        sampleCount: Int,
        sourceType: SourceType,
        decayFactor: Float
    ): AudioFrameResult? {
        if (hopBuffer == null || ring == null || hann == null || mFftBuffer == null || fft == null) return null
        val currentRing = ring!!
        val currentHann = hann!!
        val currentFftBuffer = mFftBuffer!!
        val currentFft = fft!!
        val currentMagnitude = magnitude!!

        val samplesToProcess = min(max(sampleCount, 0), hopBuffer.size)

        for (i in 0 until samplesToProcess) {
            currentRing[ringPosition] = hopBuffer[i] / 32768f
            ringPosition = (ringPosition + 1) % analysisWindow
            filled = min(filled + 1, analysisWindow)
        }
        if (filled < analysisWindow) return null

        // Reset buffer (important for Zero Padding)
        for (i in currentFftBuffer.indices) currentFftBuffer[i] = 0.0

        // Fill buffer with audio data * Hann window
        for (i in 0 until analysisWindow) {
            currentFftBuffer[i] = (currentRing[(ringPosition + i) % analysisWindow] * currentHann[i]).toDouble()
        }

        try {
            currentFft.realForwardFull(currentFftBuffer)
        } catch (e: Exception) {
            Log.e("AudioProcessor", "FFT failed", e)
            return null
        }

        val halfFftSize = fftSize / 2
        val bandMax = floatArrayOf(0f, 0f, 0f)

        for (i in 0..halfFftSize) {
            if (2 * i + 1 >= currentFftBuffer.size) break
            val re = currentFftBuffer[2 * i]
            val im = currentFftBuffer[2 * i + 1]
            val mag = (hypot(re, im) / (analysisWindow / 2.0)).toFloat()
            val freq = i * hzPerBin

            val boost = 1f + (freq / 10000f) * 4f
            val rawMag = mag * boost

            if (i < currentMagnitude.size) {
                currentMagnitude[i] = rawMag
                if (freq < 250f) bandMax[0] = max(bandMax[0], rawMag)
                else if (freq < 4000f) bandMax[1] = max(bandMax[1], rawMag)
                else if (freq <= 16000f) bandMax[2] = max(bandMax[2], rawMag)
            }
        }

        // AGC Logic...
        for (i in 0..2) {
            val slowDecay = if (sourceType == SourceType.MIC) 0.995f else DECAY_SLOW
            val decay = if (bandMax[i] > mRunningMax[i]) 0.7f else slowDecay
            mRunningMax[i] = max(mRunningMax[i] * decay, bandMax[i])
            val effectiveMax = max(mRunningMax[i], 0.001f)
            val target = TARGET_PEAK
            var desiredGain: Float

            if (sourceType == SourceType.NETWORK || sourceType == SourceType.VIZUALIZER) {
                desiredGain = 1.0f
            } else {
                desiredGain = target / effectiveMax
                if (sourceType == SourceType.INTERNAL || sourceType == SourceType.ROOT) {
                    mBandGain[i] = max(0.7f, min(1.4f, desiredGain))
                } else {
                    val calcGain = max(0.1f, min(150.0f, desiredGain))
                    desiredGain = if (effectiveMax < 0.001f) min(calcGain, 1.0f) else calcGain
                }
            }

            val smoothing: Float = if (sourceType == SourceType.MIC) {
                if (desiredGain < mBandGain[i]) 0.2f else 0.04f
            } else {
                if (desiredGain < mBandGain[i]) GAIN_SMOOTHING_ATTACK else GAIN_SMOOTHING_DECAY
            }

            if (sourceType == SourceType.NETWORK || sourceType == SourceType.VIZUALIZER) {
                mBandGain[i] = 1.0f
            } else if (sourceType == SourceType.INTERNAL || sourceType == SourceType.ROOT) {
                val internalSmoothing = smoothing * 0.1f
                mBandGain[i] = (mBandGain[i] * (1f - internalSmoothing)) + (desiredGain * internalSmoothing)
            } else {
                mBandGain[i] = (mBandGain[i] * (1f - smoothing)) + (desiredGain * smoothing)
            }
        }

        val p0 = log10(86.6)
        val p1 = log10(1000.0)
        val p2 = log10(8000.0)

        for (i in 0 until 512) {
            val fLow = FFT_FREQ_RANGES[i][0]
            val fHigh = FFT_FREQ_RANGES[i][1]
            val fCenter = (fLow + fHigh) / 2f
            val logF = log10(max(1.0f, fCenter).toDouble())

            val interpolatedGain: Float = if (logF <= p0) mBandGain[0]
            else if (logF < p1) {
                val t = ((logF - p0) / (p1 - p0)).toFloat()
                mBandGain[0] * (1f - t) + mBandGain[1] * t
            } else if (logF < p2) {
                val t = ((logF - p1) / (p2 - p1)).toFloat()
                mBandGain[1] * (1f - t) + mBandGain[2] * t
            } else mBandGain[2]

            val gain = interpolatedGain * mManualGain

            val rawVal: Int
            if (mHighQualityAnalysis) {
                val startBin = max(0, (fLow / hzPerBin).toInt())
                val endBin = min(currentMagnitude.size - 1, ceil(fHigh / hzPerBin).toInt())
                var maxMag = 0f
                for (b in startBin..endBin) {
                    if (currentMagnitude[b] > maxMag) {
                        maxMag = currentMagnitude[b]
                    }
                }

                val continuousBin = max(0f, min(fCenter / hzPerBin, currentMagnitude.size - 1f))
                val b0 = min(continuousBin.toInt(), currentMagnitude.size - 1)
                val b1 = min(b0 + 1, currentMagnitude.size - 1)
                val t = continuousBin - b0
                val interpolatedMag = currentMagnitude[b0] * (1f - t) + currentMagnitude[b1] * t

                val magVal = max(maxMag, interpolatedMag)
                val scaledMag = magVal * gain

                val db = (20.0 * log10((scaledMag + 1e-9).toDouble())).toFloat()
                val dbMin = if (fCenter < 150f) (-30.0f / mHqPunchiness) else (-30.0f * mHqBackgroundNoise)
                val dbMax = 0.0f
                var norm = (db - dbMin) / (dbMax - dbMin)
                if (norm < 0f) norm = 0f
                if (norm > 1f) norm = 1f

                rawVal = (norm * 4095f).toInt()
            } else {
                val continuousBin = max(0f, min(fCenter / hzPerBin, currentMagnitude.size - 1f))
                val b0 = continuousBin.toInt()
                val b1 = min(b0 + 1, currentMagnitude.size - 1)
                val t = continuousBin - b0
                val logMag = currentMagnitude[b0] * (1f - t) + currentMagnitude[b1] * t

                rawVal = min(4095, (logMag * 4095f * gain).toInt())
            }

            mRawFFT[i] = rawVal
        }

        return AudioFrameResult(mRawFFT.clone())
    }

    companion object {
        private const val DECAY_SLOW = 0.998f
        private const val GAIN_SMOOTHING_ATTACK = 0.15f
        private const val GAIN_SMOOTHING_DECAY = 0.02f
        private const val TARGET_PEAK = 0.6f

        @JvmField
        val FFT_FREQ_RANGES = Array(512) { FloatArray(2) }

        init {
            val fMin = 30f
            val fMax = 16000f
            for (i in 0 until 512) {
                FFT_FREQ_RANGES[i][0] = (fMin * (fMax / fMin).toDouble().pow(i.toDouble() / 512.0)).toFloat()
                FFT_FREQ_RANGES[i][1] = (fMin * (fMax / fMin).toDouble().pow((i + 1).toDouble() / 512.0)).toFloat()
            }
        }

        private fun buildHannWindow(size: Int): FloatArray {
            val hann = FloatArray(size)
            val denom = max(1.0, (size - 1).toDouble())
            for (i in 0 until size) {
                val phase = (2.0 * Math.PI * i) / denom
                hann[i] = (0.5 * (1.0 - cos(phase))).toFloat()
            }
            return hann
        }

        @JvmStatic
        fun findLogBinIndex(freq: Float): Int {
            for (i in 0 until 512) {
                if (freq >= FFT_FREQ_RANGES[i][0] && freq <= FFT_FREQ_RANGES[i][1]) return i
            }
            return if (freq < 30f) 0 else 511
        }
    }

    class VisualizerConfig(
        @JvmField val presetKey: String,
        @JvmField val name: String,
        @JvmField val description: String,
        @JvmField val decay: Float,
        @JvmField val zones: Array<ZoneSpec>,
        @JvmField val uniqueRanges: Array<FrequencyRange>,
        @JvmField val zoneToRangeIndices: Array<IntArray>
    )

    class ZoneSpec(
        @JvmField val lowHz: Float,
        @JvmField val highHz: Float,
        @JvmField val lowPercent: Float,
        @JvmField val highPercent: Float
    ) {
        fun hasPercentSlice(): Boolean = !lowPercent.isNaN() && !highPercent.isNaN()
    }

    class FrequencyRange(
        @JvmField val lowHz: Float,
        @JvmField val highHz: Float
    ) {
        @JvmField val logBinLo: Int = findLogBinIndex(lowHz)
        @JvmField val logBinHi: Int = findLogBinIndex(highHz)
    }

    class AudioFrameResult(
        @JvmField val fftraw: IntArray
    )
}
