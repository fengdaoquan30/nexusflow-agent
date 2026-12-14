package com.nexusflow.agent.tool;

import com.nexusflow.agent.domain.dto.ToolDescriptor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 安全数学表达式计算工具（递归下降解析，无脚本注入风险）
 */
@Component
public class CalculatorTool implements AgentTool {

    @Override
    public String getName() {
        return "calculator";
    }

    @Override
    public ToolDescriptor getDescriptor() {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", Map.of(
                "expression", Map.of("type", "string", "description", "数学表达式，如 (1280 * 0.85) + 320 / 4 或 sqrt(144)")
        ));
        schema.put("required", new String[]{"expression"});

        return ToolDescriptor.builder()
                .name(getName())
                .displayName("科学计算器")
                .description("精确计算四则运算、幂运算、括号优先级以及 sqrt / abs / round 函数表达式")
                .category("COMPUTE")
                .parametersSchema(schema)
                .exampleInput("{\"expression\": \"(1280 * 0.85) + 320 / 4\"}")
                .build();
    }

    @Override
    public String execute(Map<String, Object> arguments) {
        String expr = arguments != null && arguments.get("expression") != null
                ? String.valueOf(arguments.get("expression")).trim()
                : "";
        if (expr.isEmpty()) {
            return "错误: 缺少 expression 参数";
        }
        try {
            String sanitized = expr.replace("×", "*").replace("÷", "/").replace("（", "(").replace("）", ")");
            double val = new Parser(sanitized).parse();
            if (Double.isNaN(val) || Double.isInfinite(val)) {
                return "计算异常: 结果超出有效数值范围 (NaN/Infinity)";
            }
            BigDecimal bd = BigDecimal.valueOf(val).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros();
            return "表达式 `" + expr + "` 的计算结果为: **" + bd.toPlainString() + "**";
        } catch (Exception ex) {
            return "计算失败: 无法解析表达式 `" + expr + "` (" + ex.getMessage() + ")";
        }
    }

    private static final class Parser {
        private final String s;
        private int pos = -1;
        private int ch;

        Parser(String s) {
            this.s = s;
        }

        double parse() {
            nextChar();
            double x = parseExpression();
            if (pos < s.length()) {
                throw new IllegalArgumentException("Unexpected char: " + (char) ch);
            }
            return x;
        }

        private void nextChar() {
            ch = (++pos < s.length()) ? s.charAt(pos) : -1;
        }

        private boolean eat(int charToEat) {
            while (ch == ' ') {
                nextChar();
            }
            if (ch == charToEat) {
                nextChar();
                return true;
            }
            return false;
        }

        private double parseExpression() {
            double x = parseTerm();
            for (;;) {
                if (eat('+')) {
                    x += parseTerm();
                } else if (eat('-')) {
                    x -= parseTerm();
                } else {
                    return x;
                }
            }
        }

        private double parseTerm() {
            double x = parseFactor();
            for (;;) {
                if (eat('*')) {
                    x *= parseFactor();
                } else if (eat('/')) {
                    double d = parseFactor();
                    if (Math.abs(d) < 1e-15) {
                        throw new ArithmeticException("除数不能为 0");
                    }
                    x /= d;
                } else if (eat('%')) {
                    x = x % parseFactor();
                } else {
                    return x;
                }
            }
        }

        private double parseFactor() {
            if (eat('+')) {
                return parseFactor();
            }
            if (eat('-')) {
                return -parseFactor();
            }
            double x;
            int startPos = this.pos;
            if (eat('(')) {
                x = parseExpression();
                if (!eat(')')) {
                    throw new IllegalArgumentException("缺少右括号");
                }
            } else if ((ch >= '0' && ch <= '9') || ch == '.') {
                while ((ch >= '0' && ch <= '9') || ch == '.') {
                    nextChar();
                }
                x = Double.parseDouble(s.substring(startPos, this.pos));
            } else if (ch >= 'a' && ch <= 'z' || ch >= 'A' && ch <= 'Z') {
                while (ch >= 'a' && ch <= 'z' || ch >= 'A' && ch <= 'Z') {
                    nextChar();
                }
                String func = s.substring(startPos, this.pos).toLowerCase();
                x = parseFactor();
                x = switch (func) {
                    case "sqrt" -> Math.sqrt(x);
                    case "abs" -> Math.abs(x);
                    case "round" -> (double) Math.round(x);
                    case "sin" -> Math.sin(Math.toRadians(x));
                    case "cos" -> Math.cos(Math.toRadians(x));
                    case "log" -> Math.log(x);
                    default -> throw new IllegalArgumentException("未知函数: " + func);
                };
            } else {
                throw new IllegalArgumentException("意外字符: " + (char) ch);
            }

            if (eat('^')) {
                x = Math.pow(x, parseFactor());
            }
            return x;
        }
    }
}
