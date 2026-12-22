#ifndef MILKDROP_RENDERER_H
#define MILKDROP_RENDERER_H

#include <GLES2/gl2.h>
#include <GLES2/gl2ext.h>
#include <vector>
#include "MilkdropParser.h"
#include "MilkdropExpression.h"

class MilkdropRenderer {
private:
    int width = 0;
    int height = 0;

    // OpenGL objects
    GLuint feedbackFbo[2] = {0, 0};
    GLuint feedbackTex[2] = {0, 0};
    int currentTexIndex = 0;

    GLuint warpProgram = 0;
    GLuint waveProgram = 0;

    GLint uWarpTexLoc = -1;
    GLint uWarpColorLoc = -1;
    GLint uWarpDecayLoc = -1;

    GLint uWaveColorLoc = -1;

    // Mesh Grid (32x24 grid)
    static constexpr int GRID_X = 32;
    static constexpr int GRID_Y = 24;

    std::vector<float> meshVertices; // x, y, u, v
    std::vector<uint16_t> meshIndices;

    void initShaders();
    void initMesh();
    void initFramebuffers();
    void cleanup();

public:
    MilkdropRenderer() = default;
    ~MilkdropRenderer();

    void resize(int w, int h);
    void render(MilkdropPreset& preset, MilkdropContext& ctx, const float* fft512);
};

#endif // MILKDROP_RENDERER_H
