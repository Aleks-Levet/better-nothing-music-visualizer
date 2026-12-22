#include "MilkdropParser.h"
#include <fstream>
#include <sstream>
#include <algorithm>
#include <android/log.h>

#define LOG_TAG "MilkdropParser"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static std::string trimString(const std::string& str) {
    size_t first = str.find_first_not_of(" \t\r\n");
    if (first == std::string::npos) return "";
    size_t last = str.find_last_of(" \t\r\n");
    return str.substr(first, (last - first + 1));
}

bool MilkdropParser::parseFile(const std::string& filePath, MilkdropPreset& outPreset) {
    std::ifstream file(filePath);
    if (!file.is_open()) {
        LOGE("Failed to open preset file: %s", filePath.c_str());
        return false;
    }

    std::stringstream buffer;
    buffer << file.rdbuf();
    outPreset.filePath = filePath;

    size_t lastSlash = filePath.find_last_of("/\\");
    if (lastSlash != std::string::npos) {
        outPreset.name = filePath.substr(lastSlash + 1);
    } else {
        outPreset.name = filePath;
    }

    return parseString(buffer.str(), outPreset);
}

bool MilkdropParser::parseString(const std::string& content, MilkdropPreset& outPreset) {
    std::stringstream ss(content);
    std::string line;

    while (std::getline(ss, line)) {
        line = trimString(line);
        if (line.empty() || line[0] == '[' || line[0] == '#' || line[0] == '/') continue;

        size_t eqPos = line.find('=');
        if (eqPos == std::string::npos) continue;

        std::string key = trimString(line.substr(0, eqPos));
        std::string value = trimString(line.substr(eqPos + 1));

        if (key.rfind("per_frame_", 0) == 0) {
            MilkdropExpression exp = MilkdropExpression::parseAssignment(value);
            if (!exp.targetVar.empty()) {
                outPreset.perFrameEqs.push_back(exp);
            }
        } else if (key.rfind("per_pixel_", 0) == 0) {
            MilkdropExpression exp = MilkdropExpression::parseAssignment(value);
            if (!exp.targetVar.empty()) {
                outPreset.perPixelEqs.push_back(exp);
            }
        } else {
            try {
                if (value.find('.') != std::string::npos) {
                    outPreset.floatParams[key] = std::stof(value);
                } else {
                    outPreset.intParams[key] = std::stoi(value);
                    outPreset.floatParams[key] = static_cast<float>(std::stoi(value));
                }
            } catch (...) {
                // Non-numeric configuration
            }
        }
    }

    LOGI("Parsed preset %s with %size per_frame and %size per_pixel equations",
         outPreset.name.c_str(), outPreset.perFrameEqs.size(), outPreset.perPixelEqs.size());
    return true;
}
