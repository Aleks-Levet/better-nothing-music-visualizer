#ifndef PROJECTM_ENGINE_H
#define PROJECTM_ENGINE_H

#include <string>
#include <vector>
#include <memory>
#include <mutex>
#include "MilkdropParser.h"
#include "MilkdropExpression.h"
#include "MilkdropRenderer.h"

class ProjectMEngine {
private:
    std::mutex engineMutex;

    int width = 0;
    int height = 0;

    float fft512[512] = {0.0f};

    // Audio dynamics
    float bass = 0.0f;
    float mid = 0.0f;
    float treb = 0.0f;
    float bassAtt = 0.0f;
    float midAtt = 0.0f;
    float trebAtt = 0.0f;

    // Time & Frame
    float startTime = 0.0f;
    float currentTime = 0.0f;
    int frameCount = 0;

    MilkdropPreset activePreset;
    MilkdropContext context;
    MilkdropRenderer renderer;

    void updateAudioMetrics();

public:
    ProjectMEngine();
    ~ProjectMEngine() = default;

    void resize(int w, int h);
    void feedFft512(const float* bins, int length);
    bool loadPreset(const std::string& presetPath);
    bool loadPresetString(const std::string& presetContent);
    void renderFrame();
};

#endif // PROJECTM_ENGINE_H
