#include <jni.h>
#include <algorithm>
#include <array>
#include <string>

#include <android/log.h>
#include <projectM-4/projectM.h>
#include <projectM-4/touch.h>

namespace {
constexpr char kLogTag[] = "libprojectM";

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
    if (projectM == nullptr || fftArray == nullptr || env->GetArrayLength(fftArray) != 512) {
        return;
    }

    std::array<jint, 512> rawBins{};
    std::array<float, 512> bins{};
    env->GetIntArrayRegion(fftArray, 0, static_cast<jsize>(rawBins.size()), rawBins.data());
    if (!env->ExceptionCheck()) {
        std::transform(rawBins.begin(), rawBins.end(), bins.begin(),
                       [](jint value) { return static_cast<float>(value); });
        projectm_pcm_set_spectrum(projectM, bins.data(), static_cast<unsigned int>(bins.size()));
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
    JNIEnv* env, jobject thiz, jlong handle, jstring presetPath) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM == nullptr || presetPath == nullptr) return;

    const char* pathStr = env->GetStringUTFChars(presetPath, nullptr);
    if (pathStr == nullptr) {
        return;
    }

    projectm_load_preset_file(projectM, pathStr, true);
    env->ReleaseStringUTFChars(presetPath, pathStr);
}

JNIEXPORT void JNICALL
Java_com_better_nothing_music_vizualizer_projectm_ProjectMBridge_nativeLoadPresetString(
    JNIEnv* env, jobject thiz, jlong handle, jstring presetContent) {
    auto projectM = reinterpret_cast<projectm_handle>(handle);
    if (projectM == nullptr || presetContent == nullptr) return;

    const char* contentStr = env->GetStringUTFChars(presetContent, nullptr);
    if (contentStr == nullptr) {
        return;
    }

    projectm_load_preset_data(projectM, contentStr, true);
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

} // extern "C"
