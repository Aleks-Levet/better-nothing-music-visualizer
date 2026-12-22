#ifndef MILKDROP_PARSER_H
#define MILKDROP_PARSER_H

#include <string>
#include <unordered_map>
#include <vector>
#include "MilkdropExpression.h"

struct MilkdropPreset {
    std::string name;
    std::string filePath;

    std::unordered_map<std::string, float> floatParams;
    std::unordered_map<std::string, int> intParams;

    std::vector<MilkdropExpression> perFrameEqs;
    std::vector<MilkdropExpression> perPixelEqs;

    // Default params helper
    float getFloat(const std::string& key, float defaultVal) const {
        auto it = floatParams.find(key);
        return (it != floatParams.end()) ? it->second : defaultVal;
    }

    int getInt(const std::string& key, int defaultVal) const {
        auto it = intParams.find(key);
        return (it != intParams.end()) ? it->second : defaultVal;
    }
};

class MilkdropParser {
public:
    static bool parseFile(const std::string& filePath, MilkdropPreset& outPreset);
    static bool parseString(const std::string& content, MilkdropPreset& outPreset);
};

#endif // MILKDROP_PARSER_H
