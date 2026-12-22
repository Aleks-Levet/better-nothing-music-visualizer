#ifndef MILKDROP_EXPRESSION_H
#define MILKDROP_EXPRESSION_H

#include <string>
#include <unordered_map>
#include <vector>
#include <memory>

class MilkdropContext {
public:
    std::unordered_map<std::string, float> vars;

    float getVar(const std::string& name, float defaultVal = 0.0f) const {
        auto it = vars.find(name);
        return (it != vars.end()) ? it->second : defaultVal;
    }

    void setVar(const std::string& name, float val) {
        vars[name] = val;
    }
};

class ExpNode {
public:
    virtual ~ExpNode() = default;
    virtual float eval(MilkdropContext& ctx) = 0;
};

class MilkdropExpression {
public:
    std::string targetVar;
    std::shared_ptr<ExpNode> root;

    static MilkdropExpression parseAssignment(const std::string& line);
    static std::shared_ptr<ExpNode> parseExpression(const std::string& exprStr);
    float evaluate(MilkdropContext& ctx) const;
};

#endif // MILKDROP_EXPRESSION_H
