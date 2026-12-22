#include "MilkdropRenderer.h"
#include <cmath>
#include <algorithm>
#include <android/log.h>

#define LOG_TAG "MilkdropRenderer"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static const char* WARP_VS = R"(
attribute vec2 aPosition;
attribute vec2 aTexCoord;
varying vec2 vTexCoord;

void main() {
    vTexCoord = aTexCoord;
    gl_Position = vec4(aPosition, 0.0, 1.0);
}
)";

static const char* WARP_FS = R"(
precision mediump float;
varying vec2 vTexCoord;
uniform sampler2D uTexture;
uniform vec4 uColor;
uniform float uDecay;

void main() {
    vec4 col = texture2D(uTexture, vTexCoord);
    // Apply MilkDrop decay feedback and preset color tint
    vec3 tinted = col.rgb * uColor.rgb * uDecay;
    gl_FragColor = vec4(tinted, 1.0);
}
)";

static const char* WAVE_VS = R"(
attribute vec2 aPosition;
void main() {
    gl_Position = vec4(aPosition, 0.0, 1.0);
}
)";

static const char* WAVE_FS = R"(
precision mediump float;
uniform vec4 uColor;
void main() {
    gl_FragColor = uColor;
}
)";

MilkdropRenderer::~MilkdropRenderer() {
    cleanup();
}

void MilkdropRenderer::cleanup() {
    if (feedbackFbo[0]) glDeleteFramebuffers(2, feedbackFbo);
    if (feedbackTex[0]) glDeleteTextures(2, feedbackTex);
    if (warpProgram) glDeleteProgram(warpProgram);
    if (waveProgram) glDeleteProgram(waveProgram);
    feedbackFbo[0] = feedbackFbo[1] = 0;
    feedbackTex[0] = feedbackTex[1] = 0;
    warpProgram = waveProgram = 0;
}

static GLuint compileShader(GLenum type, const char* src) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &src, nullptr);
    glCompileShader(shader);
    GLint compiled = 0;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &compiled);
    if (!compiled) {
        GLint infoLen = 0;
        glGetShaderiv(shader, GL_INFO_LOG_LENGTH, &infoLen);
        if (infoLen) {
            std::vector<char> buf(infoLen);
            glGetShaderInfoLog(shader, infoLen, nullptr, buf.data());
            LOGE("Shader compile error: %s", buf.data());
        }
        glDeleteShader(shader);
        return 0;
    }
    return shader;
}

static GLuint createProgram(const char* vsSrc, const char* fsSrc) {
    GLuint vs = compileShader(GL_VERTEX_SHADER, vsSrc);
    GLuint fs = compileShader(GL_FRAGMENT_SHADER, fsSrc);
    if (!vs || !fs) return 0;

    GLuint prog = glCreateProgram();
    glAttachShader(prog, vs);
    glAttachShader(prog, fs);
    glLinkProgram(prog);
    GLint linked = 0;
    glGetProgramiv(prog, GL_LINK_STATUS, &linked);
    if (!linked) {
        LOGE("Program link error");
        glDeleteProgram(prog);
        return 0;
    }
    glDeleteShader(vs);
    glDeleteShader(fs);
    return prog;
}

void MilkdropRenderer::initShaders() {
    warpProgram = createProgram(WARP_VS, WARP_FS);
    waveProgram = createProgram(WAVE_VS, WAVE_FS);

    uWarpTexLoc = glGetUniformLocation(warpProgram, "uTexture");
    uWarpColorLoc = glGetUniformLocation(warpProgram, "uColor");
    uWarpDecayLoc = glGetUniformLocation(warpProgram, "uDecay");
    uWaveColorLoc = glGetUniformLocation(waveProgram, "uColor");
}

void MilkdropRenderer::initMesh() {
    meshVertices.clear();
    meshIndices.clear();

    for (int y = 0; y <= GRID_Y; ++y) {
        for (int x = 0; x <= GRID_X; ++x) {
            float u = static_cast<float>(x) / GRID_X;
            float v = static_cast<float>(y) / GRID_Y;
            float posX = u * 2.0f - 1.0f;
            float posY = v * 2.0f - 1.0f;

            // posX, posY, u, v
            meshVertices.push_back(posX);
            meshVertices.push_back(posY);
            meshVertices.push_back(u);
            meshVertices.push_back(v);
        }
    }

    for (int y = 0; y < GRID_Y; ++y) {
        for (int x = 0; x < GRID_X; ++x) {
            uint16_t topL = y * (GRID_X + 1) + x;
            uint16_t topR = topL + 1;
            uint16_t botL = (y + 1) * (GRID_X + 1) + x;
            uint16_t botR = botL + 1;

            meshIndices.push_back(topL);
            meshIndices.push_back(botL);
            meshIndices.push_back(topR);

            meshIndices.push_back(topR);
            meshIndices.push_back(botL);
            meshIndices.push_back(botR);
        }
    }
}

void MilkdropRenderer::initFramebuffers() {
    if (width <= 0 || height <= 0) return;

    if (feedbackTex[0]) glDeleteTextures(2, feedbackTex);
    if (feedbackFbo[0]) glDeleteFramebuffers(2, feedbackFbo);

    glGenTextures(2, feedbackTex);
    glGenFramebuffers(2, feedbackFbo);

    for (int i = 0; i < 2; ++i) {
        glBindTexture(GL_TEXTURE_2D, feedbackTex[i]);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);

        glBindFramebuffer(GL_FRAMEBUFFER, feedbackFbo[i]);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, feedbackTex[i], 0);

        glClearColor(0.0f, 0.0f, 0.0f, 1.0f);
        glClear(GL_COLOR_BUFFER_BIT);
    }
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
}

void MilkdropRenderer::resize(int w, int h) {
    if (width == w && height == h) return;
    width = w;
    height = h;

    if (!warpProgram) initShaders();
    initMesh();
    initFramebuffers();
}

void MilkdropRenderer::render(MilkdropPreset& preset, MilkdropContext& ctx, const float* fft512) {
    if (width <= 0 || height <= 0 || !warpProgram) return;

    int readIdx = currentTexIndex;
    int writeIdx = 1 - currentTexIndex;

    // Evaluate preset parameters
    float zoom = ctx.getVar("zoom", preset.getFloat("zoom", 1.0f));
    float rot = ctx.getVar("rot", preset.getFloat("rot", 0.0f));
    float cx = ctx.getVar("cx", preset.getFloat("cx", 0.5f));
    float cy = ctx.getVar("cy", preset.getFloat("cy", 0.5f));
    float dx = ctx.getVar("dx", preset.getFloat("dx", 0.0f));
    float dy = ctx.getVar("dy", preset.getFloat("dy", 0.0f));
    float warp = ctx.getVar("warp", preset.getFloat("warp", 1.0f));
    float sx = ctx.getVar("sx", preset.getFloat("sx", 1.0f));
    float sy = ctx.getVar("sy", preset.getFloat("sy", 1.0f));
    float decay = preset.getFloat("fDecay", 0.98f);

    int waveMode = preset.getInt("nWaveMode", 0);
    float waveR = ctx.getVar("wave_r", preset.getFloat("wave_r", 0.8f));
    float waveG = ctx.getVar("wave_g", preset.getFloat("wave_g", 0.5f));
    float waveB = ctx.getVar("wave_b", preset.getFloat("wave_b", 0.9f));
    float waveAlpha = ctx.getVar("wave_a", preset.getFloat("fWaveAlpha", 0.8f));
    float bass = ctx.getVar("bass", 1.0f);

    // Update mesh grid coordinates according to per_pixel expressions & preset warp math
    std::vector<float> dynamicVertices = meshVertices;

    for (int y = 0; y <= GRID_Y; ++y) {
        for (int x = 0; x <= GRID_X; ++x) {
            int idx = (y * (GRID_X + 1) + x) * 4;
            float u = meshVertices[idx + 2];
            float v = meshVertices[idx + 3];

            float px = u - cx;
            float py = v - cy;
            float rad = std::sqrt(px * px + py * py);
            float ang = std::atan2(py, px);

            ctx.setVar("x", u);
            ctx.setVar("y", v);
            ctx.setVar("rad", rad);
            ctx.setVar("ang", ang);

            float vZoom = zoom;
            float vRot = rot;
            float vWarp = warp;
            float vDx = dx;
            float vDy = dy;
            float vSx = sx;
            float vSy = sy;

            for (const auto& eq : preset.perPixelEqs) {
                float val = eq.evaluate(ctx);
                if (eq.targetVar == "zoom") vZoom = val;
                else if (eq.targetVar == "rot") vRot = val;
                else if (eq.targetVar == "warp") vWarp = val;
                else if (eq.targetVar == "dx") vDx = val;
                else if (eq.targetVar == "dy") vDy = val;
                else if (eq.targetVar == "sx") vSx = val;
                else if (eq.targetVar == "sy") vSy = val;
            }

            // MilkDrop coordinate transformation equations
            float zoomRad = rad / std::max(0.001f, vZoom);
            float rotAng = ang + vRot * vWarp;

            float nu = cx + (zoomRad * std::cos(rotAng)) / std::max(0.001f, vSx) - vDx;
            float nv = cy + (zoomRad * std::sin(rotAng)) / std::max(0.001f, vSy) - vDy;

            dynamicVertices[idx + 2] = std::clamp(nu, 0.0f, 1.0f);
            dynamicVertices[idx + 3] = std::clamp(nv, 0.0f, 1.0f);
        }
    }

    // 1. Render feedback texture into write framebuffer
    glBindFramebuffer(GL_FRAMEBUFFER, feedbackFbo[writeIdx]);
    glViewport(0, 0, width, height);

    glUseProgram(warpProgram);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, feedbackTex[readIdx]);
    glUniform1i(uWarpTexLoc, 0);
    glUniform4f(uWarpColorLoc, waveR, waveG, waveB, 1.0f);
    glUniform1f(uWarpDecayLoc, decay);

    GLint aPosLoc = glGetAttribLocation(warpProgram, "aPosition");
    GLint aTexLoc = glGetAttribLocation(warpProgram, "aTexCoord");

    glEnableVertexAttribArray(aPosLoc);
    glEnableVertexAttribArray(aTexLoc);

    glVertexAttribPointer(aPosLoc, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), dynamicVertices.data());
    glVertexAttribPointer(aTexLoc, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), dynamicVertices.data() + 2);

    glDrawElements(GL_TRIANGLES, meshIndices.size(), GL_UNSIGNED_SHORT, meshIndices.data());

    glDisableVertexAttribArray(aPosLoc);
    glDisableVertexAttribArray(aTexLoc);

    // 2. Render true audio-reactive spectrum from the 512 FFT bins when audio is playing
    if (fft512) {
        glUseProgram(waveProgram);
        glUniform4f(uWaveColorLoc, waveR, waveG, waveB, waveAlpha);

        std::vector<float> waveVerts;
        int mode = waveMode % 4;

        if (mode == 1) {
            // Circular / Radial spectrum ring
            int count = 128;
            for (int i = 0; i <= count; ++i) {
                float theta = (static_cast<float>(i) / count) * 2.0f * 3.14159265f;
                int bin = (i % 512);
                float mag = std::clamp(fft512[bin], 0.0f, 1.0f) * 0.6f * (0.5f + 0.5f * bass);
                float radius = 0.25f + mag;
                float x = radius * std::cos(theta);
                float y = radius * std::sin(theta) * (static_cast<float>(width) / height);
                waveVerts.push_back(x);
                waveVerts.push_back(y);
            }
        } else if (mode == 2) {
            // Starburst rays
            int count = 64;
            for (int i = 0; i < count; ++i) {
                float theta = (static_cast<float>(i) / count) * 2.0f * 3.14159265f;
                float mag = std::clamp(fft512[i * 8 % 512], 0.0f, 1.0f) * 0.8f;
                float x1 = 0.1f * std::cos(theta);
                float y1 = 0.1f * std::sin(theta) * (static_cast<float>(width) / height);
                float x2 = (0.2f + mag) * std::cos(theta);
                float y2 = (0.2f + mag) * std::sin(theta) * (static_cast<float>(width) / height);
                waveVerts.push_back(x1);
                waveVerts.push_back(y1);
                waveVerts.push_back(x2);
                waveVerts.push_back(y2);
            }
        } else {
            // Classic spectrum bars / line
            int count = 256;
            for (int i = 0; i < count; ++i) {
                float x = (static_cast<float>(i) / count) * 2.0f - 1.0f;
                float mag = std::clamp(fft512[i * 2], 0.0f, 1.0f);
                float y = mag * 1.2f - 0.6f;
                waveVerts.push_back(x);
                waveVerts.push_back(y);
            }
        }

        GLint wPosLoc = glGetAttribLocation(waveProgram, "aPosition");
        glEnableVertexAttribArray(wPosLoc);
        glVertexAttribPointer(wPosLoc, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), waveVerts.data());

        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);

        glLineWidth(3.0f);
        if (mode == 2) {
            glDrawArrays(GL_LINES, 0, waveVerts.size() / 2);
        } else {
            glDrawArrays(GL_LINE_STRIP, 0, waveVerts.size() / 2);
        }

        glDisable(GL_BLEND);
        glDisableVertexAttribArray(wPosLoc);
    }

    // 3. Render final output buffer to default screen framebuffer (0)
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glViewport(0, 0, width, height);

    glUseProgram(warpProgram);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, feedbackTex[writeIdx]);
    glUniform1i(uWarpTexLoc, 0);
    glUniform4f(uWarpColorLoc, 1.0f, 1.0f, 1.0f, 1.0f);
    glUniform1f(uWarpDecayLoc, 1.0f);

    GLint aPosLoc2 = glGetAttribLocation(warpProgram, "aPosition");
    GLint aTexLoc2 = glGetAttribLocation(warpProgram, "aTexCoord");

    glEnableVertexAttribArray(aPosLoc2);
    glEnableVertexAttribArray(aTexLoc2);

    glVertexAttribPointer(aPosLoc2, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), meshVertices.data());
    glVertexAttribPointer(aTexLoc2, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), meshVertices.data() + 2);

    glDrawElements(GL_TRIANGLES, meshIndices.size(), GL_UNSIGNED_SHORT, meshIndices.data());

    glDisableVertexAttribArray(aPosLoc2);
    glDisableVertexAttribArray(aTexLoc2);

    // Swap current texture index
    currentTexIndex = writeIdx;
}
