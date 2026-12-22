#include "ProjectMEngine.h"
#include <chrono>
#include <algorithm>
#include <cstring>
#include <cmath>
#include <android/log.h>

#define LOG_TAG "ProjectMEngine"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static float getCurrentTimeSeconds() {
    auto now = std::chrono::steady_clock::now();
    auto duration = now.time_since_epoch();
    return std::chrono::duration<float>(duration).count();
}

ProjectMEngine::ProjectMEngine() {
    startTime = getCurrentTimeSeconds();
    std::memset(fft512, 0, sizeof(fft512));
}

void ProjectMEngine::resize(int w, int h) {
    std::lock_guard<std::mutex> lock(engineMutex);
    width = w;
    height = h;
    renderer.resize(w, h);
    LOGI("Resized ProjectMEngine viewport to %dx%d", w, h);
}

void ProjectMEngine::feedFft512(const float* bins, int length) {
    std::lock_guard<std::mutex> lock(engineMutex);
    if (!bins || length <= 0) return;

    int copyLen = std::min(length, 512);
    std::memcpy(fft512, bins, copyLen * sizeof(float));
    if (copyLen < 512) {
        std::memset(fft512 + copyLen, 0, (512 - copyLen) * sizeof(float));
    }

    updateAudioMetrics();
}

void ProjectMEngine::updateAudioMetrics() {
    float sumBass = 0.0f;
    for (int i = 0; i < 30; ++i) sumBass += fft512[i];
    bass = (sumBass / 30.0f) * 2.5f;

    float sumMid = 0.0f;
    for (int i = 30; i < 180; ++i) sumMid += fft512[i];
    mid = (sumMid / 150.0f) * 2.5f;

    float sumTreb = 0.0f;
    for (int i = 180; i < 512; ++i) sumTreb += fft512[i];
    treb = (sumTreb / 332.0f) * 2.5f;

    // Smoothed / Attenuated values
    constexpr float alpha = 0.85f;
    bassAtt = bassAtt * alpha + bass * (1.0f - alpha);
    midAtt = midAtt * alpha + mid * (1.0f - alpha);
    trebAtt = trebAtt * alpha + treb * (1.0f - alpha);
}

bool ProjectMEngine::loadPreset(const std::string& presetPath) {
    std::lock_guard<std::mutex> lock(engineMutex);
    MilkdropPreset newPreset;
    if (MilkdropParser::parseFile(presetPath, newPreset)) {
        activePreset = std::move(newPreset);
        context.vars.clear();
        LOGI("Successfully loaded Milkdrop preset: %s", presetPath.c_str());
        return true;
    }
    return false;
}

bool ProjectMEngine::loadPresetString(const std::string& presetContent) {
    std::lock_guard<std::mutex> lock(engineMutex);
    MilkdropPreset newPreset;
    if (MilkdropParser::parseString(presetContent, newPreset)) {
        activePreset = std::move(newPreset);
        context.vars.clear();
        LOGI("Successfully loaded Milkdrop preset from string content");
        return true;
    }
    return false;
}

void ProjectMEngine::renderFrame() {
    std::lock_guard<std::mutex> lock(engineMutex);
    if (width <= 0 || height <= 0) return;

    float now = getCurrentTimeSeconds();
    if (startTime == 0.0f) startTime = now;
    currentTime = now - startTime;
    frameCount++;

    // Update context variables
    context.setVar("time", currentTime);
    context.setVar("fps", 60.0f);
    context.setVar("frame", static_cast<float>(frameCount));
    context.setVar("bass", bass);
    context.setVar("mid", mid);
    context.setVar("treb", treb);
    context.setVar("bass_att", bassAtt);
    context.setVar("mid_att", midAtt);
    context.setVar("treb_att", trebAtt);

    // Initialize default preset variables
    context.setVar("zoom", activePreset.getFloat("zoom", 1.0f));
    context.setVar("rot", activePreset.getFloat("rot", 0.0f));
    context.setVar("cx", activePreset.getFloat("cx", 0.5f));
    context.setVar("cy", activePreset.getFloat("cy", 0.5f));
    context.setVar("dx", activePreset.getFloat("dx", 0.0f));
    context.setVar("dy", activePreset.getFloat("dy", 0.0f));
    context.setVar("warp", activePreset.getFloat("warp", 1.0f));
    context.setVar("sx", activePreset.getFloat("sx", 1.0f));
    context.setVar("sy", activePreset.getFloat("sy", 1.0f));
    context.setVar("wave_r", activePreset.getFloat("wave_r", 0.8f));
    context.setVar("wave_g", activePreset.getFloat("wave_g", 0.8f));
    context.setVar("wave_b", activePreset.getFloat("wave_b", 0.8f));
    context.setVar("wave_x", activePreset.getFloat("wave_x", 0.5f));
    context.setVar("wave_y", activePreset.getFloat("wave_y", 0.5f));

    // Evaluate per-frame equations from the .milk preset
    for (const auto& eq : activePreset.perFrameEqs) {
        float val = eq.evaluate(context);
        if (!eq.targetVar.empty()) {
            context.setVar(eq.targetVar, val);
        }
    }

    // Render frame
    renderer.render(activePreset, context, fft512);
}
