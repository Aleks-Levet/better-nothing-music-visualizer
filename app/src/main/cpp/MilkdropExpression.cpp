#include "MilkdropExpression.h"
#include <cmath>
#include <algorithm>
#include <cctype>
#include <sstream>
#include <stack>
#include <android/log.h>

#define LOG_TAG "MilkdropExpression"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

class ConstNode : public ExpNode {
    float val;
public:
    explicit ConstNode(float v) : val(v) {}
    float eval(MilkdropContext&) override { return val; }
};

class VarNode : public ExpNode {
    std::string name;
public:
    explicit VarNode(std::string n) : name(std::move(n)) {}
    float eval(MilkdropContext& ctx) override { return ctx.getVar(name, 0.0f); }
};

class BinaryNode : public ExpNode {
    char op;
    std::shared_ptr<ExpNode> left, right;
public:
    BinaryNode(char o, std::shared_ptr<ExpNode> l, std::shared_ptr<ExpNode> r)
        : op(o), left(std::move(l)), right(std::move(r)) {}

    float eval(MilkdropContext& ctx) override {
        float l = left ? left->eval(ctx) : 0.0f;
        float r = right ? right->eval(ctx) : 0.0f;
        switch (op) {
            case '+': return l + r;
            case '-': return l - r;
            case '*': return l * r;
            case '/': return (r != 0.0f) ? (l / r) : 0.0f;
            case '%': return (r != 0.0f) ? std::fmod(l, r) : 0.0f;
            case '^': return std::pow(l, r);
            case '>': return (l > r) ? 1.0f : 0.0f;
            case '<': return (l < r) ? 1.0f : 0.0f;
            default: return 0.0f;
        }
    }
};

class FuncNode : public ExpNode {
    std::string name;
    std::vector<std::shared_ptr<ExpNode>> args;
public:
    FuncNode(std::string n, std::vector<std::shared_ptr<ExpNode>> a)
        : name(std::move(n)), args(std::move(a)) {}

    float eval(MilkdropContext& ctx) override {
        float a0 = (args.size() > 0 && args[0]) ? args[0]->eval(ctx) : 0.0f;
        float a1 = (args.size() > 1 && args[1]) ? args[1]->eval(ctx) : 0.0f;
        float a2 = (args.size() > 2 && args[2]) ? args[2]->eval(ctx) : 0.0f;

        if (name == "sin") return std::sin(a0);
        if (name == "cos") return std::cos(a0);
        if (name == "tan") return std::tan(a0);
        if (name == "asin") return std::asin(std::clamp(a0, -1.0f, 1.0f));
        if (name == "acos") return std::acos(std::clamp(a0, -1.0f, 1.0f));
        if (name == "atan") return std::atan(a0);
        if (name == "sqr") return a0 * a0;
        if (name == "sqrt") return (a0 >= 0.0f) ? std::sqrt(a0) : 0.0f;
        if (name == "pow") return std::pow(a0, a1);
        if (name == "abs") return std::abs(a0);
        if (name == "min") return std::min(a0, a1);
        if (name == "max") return std::max(a0, a1);
        if (name == "above") return (a0 > a1) ? 1.0f : 0.0f;
        if (name == "below") return (a0 < a1) ? 1.0f : 0.0f;
        if (name == "equal") return (std::abs(a0 - a1) < 1e-5f) ? 1.0f : 0.0f;
        if (name == "if") return (a0 != 0.0f) ? a1 : a2;
        if (name == "sign") return (a0 > 0.0f) ? 1.0f : ((a0 < 0.0f) ? -1.0f : 0.0f);
        if (name == "log") return (a0 > 0.0f) ? std::log(a0) : 0.0f;
        if (name == "exp") return std::exp(a0);
        if (name == "int") return std::floor(a0);

        return a0;
    }
};

static std::string trim(const std::string& str) {
    size_t first = str.find_first_not_of(" \t\r\n");
    if (first == std::string::npos) return "";
    size_t last = str.find_last_of(" \t\r\n");
    return str.substr(first, (last - first + 1));
}

MilkdropExpression MilkdropExpression::parseAssignment(const std::string& line) {
    MilkdropExpression exp;
    std::string s = trim(line);
    if (s.empty() || s[0] == '/' || s[0] == '#') return exp;

    size_t eqPos = s.find('=');
    if (eqPos != std::string::npos) {
        exp.targetVar = trim(s.substr(0, eqPos));
        std::string expr = trim(s.substr(eqPos + 1));
        if (!expr.empty() && expr.back() == ';') expr.pop_back();
        exp.root = parseExpression(expr);
    }
    return exp;
}

std::shared_ptr<ExpNode> MilkdropExpression::parseExpression(const std::string& exprStr) {
    std::string s = trim(exprStr);
    if (s.empty()) return std::make_shared<ConstNode>(0.0f);

    // Check if simple constant float
    try {
        size_t idx;
        float val = std::stof(s, &idx);
        if (idx == s.length()) {
            return std::make_shared<ConstNode>(val);
        }
    } catch (...) {}

    // Function call detection
    size_t pOpen = s.find('(');
    if (pOpen != std::string::npos && pOpen > 0 && s.back() == ')') {
        std::string funcName = trim(s.substr(0, pOpen));
        bool isAlpha = true;
        for (char c : funcName) {
            if (!std::isalnum(c) && c != '_') { isAlpha = false; break; }
        }
        if (isAlpha) {
            std::string argStr = s.substr(pOpen + 1, s.length() - pOpen - 2);
            std::vector<std::shared_ptr<ExpNode>> args;
            std::stringstream ss(argStr);
            std::string segment;
            int depth = 0;
            std::string currentArg;

            for (char c : argStr) {
                if (c == '(') depth++;
                else if (c == ')') depth--;

                if (c == ',' && depth == 0) {
                    args.push_back(parseExpression(currentArg));
                    currentArg.clear();
                } else {
                    currentArg += c;
                }
            }
            if (!currentArg.empty()) {
                args.push_back(parseExpression(currentArg));
            }
            return std::make_shared<FuncNode>(funcName, args);
        }
    }

    // Binary operator splitting (+ and - at top level)
    int depth = 0;
    for (int i = (int)s.length() - 1; i >= 0; --i) {
        char c = s[i];
        if (c == ')') depth++;
        else if (c == '(') depth--;
        else if (depth == 0 && (c == '+' || c == '-') && i > 0) {
            std::string lStr = s.substr(0, i);
            std::string rStr = s.substr(i + 1);
            return std::make_shared<BinaryNode>(c, parseExpression(lStr), parseExpression(rStr));
        }
    }

    // Binary operator splitting (* and / at top level)
    depth = 0;
    for (int i = (int)s.length() - 1; i >= 0; --i) {
        char c = s[i];
        if (c == ')') depth++;
        else if (c == '(') depth--;
        else if (depth == 0 && (c == '*' || c == '/') && i > 0) {
            std::string lStr = s.substr(0, i);
            std::string rStr = s.substr(i + 1);
            return std::make_shared<BinaryNode>(c, parseExpression(lStr), parseExpression(rStr));
        }
    }

    // Parentheses stripping
    if (s.front() == '(' && s.back() == ')') {
        return parseExpression(s.substr(1, s.length() - 2));
    }

    // Default variable
    return std::make_shared<VarNode>(s);
}

float MilkdropExpression::evaluate(MilkdropContext& ctx) const {
    return root ? root->eval(ctx) : 0.0f;
}
