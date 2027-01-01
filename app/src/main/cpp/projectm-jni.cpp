#include <jni.h>
#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <string>

#include <android/log.h>
#include <projectM-4/projectM.h>
#include <projectM-4/touch.h>

namespace {
constexpr char kLogTag[] = "libprojectM";
constexpr size_t kSpectrumSamples = 512;
constexpr size_t kWaveformSamples = 480;
constexpr double kSyntheticSampleRate = 32000.0;
constexpr double kPi = 3.14159265358979323846;
constexpr float kMaximumWaveformRms = 0.35f;

struct WaveformOscillator {
    double phaseSine;
    double phaseCosine;
    double initialPhase;
    double phaseStep;
    double stepSine;
    double stepCosine;
    double frameStepSine;
    double frameStepCosine;
};

std::array<WaveformOscillator, kSpectrumSamples> createWaveformOscillators() {
    std::array<WaveformOscillator, kSpectrumSamples> oscillators{};
    for (size_t bin = 0; bin < oscillators.size(); ++bin) {
        const double frequency = 20.0 * std::pow(
            15000.0 / 20.0, (static_cast<double>(bin) + 0.5) / kSpectrumSamples);
        const double phaseStep = 2.0 * kPi * frequency / kSyntheticSampleRate;
        const double initialPhase = static_cast<double>(bin) * 2.399963229728653;
        const double framePhaseStep = phaseStep * kWaveformSamples;

        oscillators[bin] = {
            std::sin(initialPhase),
            std::cos(initialPhase),
            initialPhase,
            phaseStep,
            std::sin(phaseStep),
            std::cos(phaseStep),
            std::sin(framePhaseStep),
            std::cos(framePhaseStep),
        };
    }
    return oscillators;
}

std::array<WaveformOscillator, kSpectrumSamples>& waveformOscillators() {
    static auto oscillators = createWaveformOscillators();
    return oscillators;
}

std::array<float, kWaveformSamples> synthesizeWaveform(
    const std::array<float, kSpectrumSamples>& spectrum, uint64_t frame) {
    std::array<float, kWaveformSamples> waveform{};
    auto& oscillators = waveformOscillators();

    for (size_t bin = 0; bin < kSpectrumSamples; ++bin) {
        const double amplitude = std::clamp(spectrum[bin] / 4095.0, 0.0, 1.0);
        auto& oscillator = oscillators[bin];

        if ((frame & 0xFF) == 0) {
            const double phase = std::fmod(
                static_cast<double>(frame) * kWaveformSamples * oscillator.phaseStep +
                    oscillator.initialPhase,
                2.0 * kPi);
            oscillator.phaseSine = std::sin(phase);
            oscillator.phaseCosine = std::cos(phase);
        }

        if (amplitude == 0.0) {
            const double nextSine = oscillator.phaseSine * oscillator.frameStepCosine +
                oscillator.phaseCosine * oscillator.frameStepSine;
            oscillator.phaseCosine = oscillator.phaseCosine * oscillator.frameStepCosine -
                oscillator.phaseSine * oscillator.frameStepSine;
            oscillator.phaseSine = nextSine;
            continue;
        }
        double sine = oscillator.phaseSine;
        double cosine = oscillator.phaseCosine;

        for (float& sample : waveform) {
            sample += static_cast<float>(amplitude * sine);
            const double nextSine = sine * oscillator.stepCosine +
                cosine * oscillator.stepSine;
            cosine = cosine * oscillator.stepCosine - sine * oscillator.stepSine;
            sine = nextSine;
        }
        oscillator.phaseSine = sine;
        oscillator.phaseCosine = cosine;
    }

    double meanSquare = 0.0;
    double peak = 0.0;
    for (float sample : waveform) {
        meanSquare += static_cast<double>(sample) * sample;
        peak = std::max(peak, std::abs(static_cast<double>(sample)));
    }
    const double rms = std::sqrt(meanSquare / kWaveformSamples);
    if (rms > 0.0) {
        const double scale = std::min({1.0, kMaximumWaveformRms / rms, 0.9 / peak});
        for (float& sample : waveform) {
            sample = static_cast<float>(sample * scale);
        }
    }
    return waveform;
}

void onPresetLoadFailed(const char* presetFilename, const char* message, void*) {
    __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Failed to load preset '%s': %s",
                        presetFilename != nullptr ? presetFilename : "",
                        message != nullptr ? message : "unknown error");
}
} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeCreate(
    JNIEnv* env, jobject thiz, jstring texturePath) {
    projectm_handle projectM = projectm_create();
    if (projectM == nullptr) {
        return 0;
    }

    projectm_set_preset_switch_failed_event_callback(projectM, onPresetLoadFailed, nullptr);

    if (texturePath != nullptr) {
        const char* path = env->GetStringUTFChars(texturePath, nullptr);
        if (path == nullptr) {
            projectm_destroy(projectM);
            return 0;
        }
        const char* texturePaths[] = {path};
        projectm_set_texture_search_paths(projectM, texturePaths, 1);
        env->ReleaseStringUTFChars(texturePath, path);
    }

    projectm_set_fps(projectM, 60);
    projectm_set_preset_duration(projectM, 60.0);
    return reinterpret_cast<jlong>(projectM);
}

JNIEXPORT void JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeDestroy(
    JNIEnv* env, jobject thiz, jlong handle) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM != nullptr) {
        projectm_destroy(projectM);
    }
}

JNIEXPORT void JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeResize(
    JNIEnv* env, jobject thiz, jlong handle, jint width, jint height) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM != nullptr && width > 0 && height > 0) {
        projectm_set_window_size(projectM, static_cast<size_t>(width), static_cast<size_t>(height));
    }
}

JNIEXPORT void JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeFeedFft512(
    JNIEnv* env, jobject thiz, jlong handle, jintArray fftArray) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM == nullptr || fftArray == nullptr ||
        env->GetArrayLength(fftArray) != static_cast<jsize>(kSpectrumSamples)) {
        return;
    }

    static uint64_t waveformFrame = 0;
    std::array<jint, kSpectrumSamples> rawBins{};
    std::array<float, kSpectrumSamples> bins{};
    env->GetIntArrayRegion(fftArray, 0, static_cast<jsize>(rawBins.size()), rawBins.data());
    if (!env->ExceptionCheck()) {
        std::transform(rawBins.begin(), rawBins.end(), bins.begin(),
                       [](jint value) { return static_cast<float>(value); });
        projectm_pcm_set_spectrum(projectM, bins.data(), static_cast<unsigned int>(bins.size()));

        // Supply waveform data synthesized from the FFT magnitudes, never captured PCM.
        const auto waveform = synthesizeWaveform(bins, waveformFrame++);
        projectm_pcm_add_float(projectM, waveform.data(), static_cast<unsigned int>(waveform.size()),
                               PROJECTM_MONO);
    }
}

JNIEXPORT void JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeTouchDown(
    JNIEnv*, jobject, jlong handle, jint pointerId, jfloat x, jfloat y, jint pressure, jint touchType) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM != nullptr) {
        projectm_touch_pointer(projectM, static_cast<uint32_t>(pointerId), x, y, pressure,
                               static_cast<projectm_touch_type>(touchType));
    }
}

JNIEXPORT void JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeTouchMove(
    JNIEnv*, jobject, jlong handle, jint pointerId, jfloat x, jfloat y, jint pressure) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM != nullptr) {
        projectm_touch_drag_pointer(projectM, static_cast<uint32_t>(pointerId), x, y, pressure);
    }
}

JNIEXPORT void JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeTouchUp(
    JNIEnv*, jobject, jlong handle, jint pointerId) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM != nullptr) {
        projectm_touch_destroy_pointer(projectM, static_cast<uint32_t>(pointerId));
    }
}

JNIEXPORT void JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeTouchCancel(
    JNIEnv*, jobject, jlong handle) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM != nullptr) {
        projectm_touch_destroy_all(projectM);
    }
}

JNIEXPORT void JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeLoadPreset(
    JNIEnv* env, jobject thiz, jlong handle, jstring presetPath, jboolean smoothTransition) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM == nullptr || presetPath == nullptr) return;

    const char* pathStr = env->GetStringUTFChars(presetPath, nullptr);
    if (pathStr == nullptr) {
        return;
    }

    projectm_load_preset_file(projectM, pathStr, smoothTransition == JNI_TRUE);
    env->ReleaseStringUTFChars(presetPath, pathStr);
}

JNIEXPORT void JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeLoadPresetString(
    JNIEnv* env, jobject thiz, jlong handle, jstring presetContent, jboolean smoothTransition) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM == nullptr || presetContent == nullptr) return;

    const char* contentStr = env->GetStringUTFChars(presetContent, nullptr);
    if (contentStr == nullptr) {
        return;
    }

    projectm_load_preset_data(projectM, contentStr, smoothTransition == JNI_TRUE);
    env->ReleaseStringUTFChars(presetContent, contentStr);
}

JNIEXPORT void JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeRenderFrame(
    JNIEnv* env, jobject thiz, jlong handle) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM != nullptr) {
        projectm_opengl_render_frame(projectM);
    }
}

JNIEXPORT void JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeSetFps(
    JNIEnv* env, jobject thiz, jlong handle, jint fps) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM != nullptr && fps > 0) {
        projectm_set_fps(projectM, fps);
    }
}

} // extern "C"
