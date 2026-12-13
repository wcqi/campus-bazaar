package com.campusbazaar.common;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 纯 Java SE 实现的轻量级 JSON 序列化与解析工具类（不依赖 Jackson/Gson）。
 */
public final class JsonUtil {
    /** 统一的时间格式化样式，方便前端直接展示。 */
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private JsonUtil() { }

    /** 将 Java 对象（Map、List、Jsonable、基础类型等）转换为 JSON 字符串。 */
    public static String toJson(Object value) {
        StringBuilder sb = new StringBuilder();
        appendJson(sb, value);
        return sb.toString();
    }

    /** 将 JSON 对象字符串解析为键值对 Map；格式不合法时抛出 400 ApiException。 */
    public static Map<String, Object> parseObject(String json) {
        if (json == null || json.isBlank()) {
            throw new ApiException(400, "请求体不能为空，请传入 JSON 对象");
        }
        Parser parser = new Parser(json);
        Object parsed = parser.parseValue();
        parser.skipWhitespace();
        if (!parser.isEnd()) {
            throw new ApiException(400, "JSON 格式错误：存在多余字符（位置 " + parser.pos + "）");
        }
        if (!(parsed instanceof Map<?, ?>)) {
            throw new ApiException(400, "JSON 根节点必须是对象（{...}）");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) parsed;
        return map;
    }

    /** 安全读取字符串字段；值为 null 时返回 null，非字符串尝试转文本。 */
    public static String getString(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val == null) {
            return null;
        }
        if (val instanceof String) {
            return (String) val;
        }
        return String.valueOf(val);
    }

    /** 安全读取 Long 字段；支持 JSON 数字或纯数字字符串。 */
    public static Long getLong(Map<String, Object> map, String key, String fieldLabel) {
        Object val = map.get(key);
        if (val == null) {
            return null;
        }
        if (val instanceof Long) {
            return (Long) val;
        }
        if (val instanceof Number) {
            try {
                return new BigDecimal(val.toString()).longValueExact();
            } catch (ArithmeticException e) {
                throw new ApiException(400, fieldLabel + "必须是整数");
            }
        }
        if (val instanceof String && !((String) val).isBlank()) {
            try {
                return Long.parseLong(((String) val).trim());
            } catch (NumberFormatException e) {
                throw new ApiException(400, fieldLabel + "必须是整数");
            }
        }
        throw new ApiException(400, fieldLabel + "格式不正确");
    }

    /** 安全读取 Integer 字段；支持 JSON 数字或纯数字字符串。 */
    public static Integer getInt(Map<String, Object> map, String key, String fieldLabel) {
        Long val = getLong(map, key, fieldLabel);
        if (val == null) {
            return null;
        }
        if (val < Integer.MIN_VALUE || val > Integer.MAX_VALUE) {
            throw new ApiException(400, fieldLabel + "超出整数范围");
        }
        return val.intValue();
    }

    /** 安全读取 BigDecimal 金额字段；支持 JSON 数字或数字字符串。 */
    public static BigDecimal getBigDecimal(Map<String, Object> map, String key, String fieldLabel) {
        Object val = map.get(key);
        if (val == null) {
            return null;
        }
        if (val instanceof BigDecimal) {
            return (BigDecimal) val;
        }
        if (val instanceof Number) {
            return new BigDecimal(val.toString());
        }
        if (val instanceof String && !((String) val).isBlank()) {
            try {
                return new BigDecimal(((String) val).trim());
            } catch (NumberFormatException e) {
                throw new ApiException(400, fieldLabel + "必须是有效数字");
            }
        }
        throw new ApiException(400, fieldLabel + "格式不正确");
    }

    private static void appendJson(StringBuilder sb, Object value) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof Jsonable) {
            appendJson(sb, ((Jsonable) value).toMap());
        } else if (value instanceof String) {
            appendEscapedString(sb, (String) value);
        } else if (value instanceof BigDecimal) {
            sb.append(((BigDecimal) value).toPlainString());
        } else if (value instanceof Number || value instanceof Boolean) {
            sb.append(value);
        } else if (value instanceof LocalDateTime) {
            appendEscapedString(sb, ((LocalDateTime) value).format(DATE_TIME_FORMATTER));
        } else if (value instanceof Map<?, ?>) {
            appendMap(sb, (Map<?, ?>) value);
        } else if (value instanceof Collection<?>) {
            appendCollection(sb, (Collection<?>) value);
        } else {
            appendEscapedString(sb, value.toString());
        }
    }

    private static void appendMap(StringBuilder sb, Map<?, ?> map) {
        sb.append('{');
        boolean first = true;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            appendEscapedString(sb, String.valueOf(entry.getKey()));
            sb.append(':');
            appendJson(sb, entry.getValue());
        }
        sb.append('}');
    }

    private static void appendCollection(StringBuilder sb, Collection<?> items) {
        sb.append('[');
        boolean first = true;
        for (Object item : items) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            appendJson(sb, item);
        }
        sb.append(']');
    }

    private static void appendEscapedString(StringBuilder sb, String text) {
        sb.append('"');
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            switch (ch) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (ch < 0x20) {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                    break;
            }
        }
        sb.append('"');
    }

    /** 简易递归下降 JSON 解析器，完整支持字符串转义、数字、布尔、null、数组和嵌套对象。 */
    private static final class Parser {
        private final String input;
        private int pos;

        private Parser(String input) {
            this.input = input;
        }

        private boolean isEnd() {
            return pos >= input.length();
        }

        private void skipWhitespace() {
            while (!isEnd() && Character.isWhitespace(input.charAt(pos))) {
                pos++;
            }
        }

        private Object parseValue() {
            skipWhitespace();
            if (isEnd()) {
                throw new ApiException(400, "JSON 格式不完整");
            }
            char ch = input.charAt(pos);
            switch (ch) {
                case '{': return parseObject();
                case '[': return parseArray();
                case '"': return parseString();
                case 't': return parseLiteral("true", Boolean.TRUE);
                case 'f': return parseLiteral("false", Boolean.FALSE);
                case 'n': return parseLiteral("null", null);
                default:
                    if (ch == '-' || (ch >= '0' && ch <= '9')) {
                        return parseNumber();
                    }
                    throw new ApiException(400, "JSON 格式错误：意外字符 '" + ch + "'（位置 " + pos + "）");
            }
        }

        private Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> map = new LinkedHashMap<>();
            skipWhitespace();
            if (!isEnd() && input.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                if (isEnd() || input.charAt(pos) != '"') {
                    throw new ApiException(400, "JSON 对象的键必须用双引号包裹（位置 " + pos + "）");
                }
                String key = parseString();
                skipWhitespace();
                expect(':');
                Object value = parseValue();
                map.put(key, value);
                skipWhitespace();
                if (isEnd()) {
                    throw new ApiException(400, "JSON 对象未正常闭合");
                }
                char next = input.charAt(pos++);
                if (next == '}') {
                    return map;
                }
                if (next != ',') {
                    throw new ApiException(400, "JSON 对象缺少逗号或右大括号（位置 " + (pos - 1) + "）");
                }
            }
        }

        private List<Object> parseArray() {
            expect('[');
            List<Object> list = new ArrayList<>();
            skipWhitespace();
            if (!isEnd() && input.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                if (isEnd()) {
                    throw new ApiException(400, "JSON 数组未正常闭合");
                }
                char next = input.charAt(pos++);
                if (next == ']') {
                    return list;
                }
                if (next != ',') {
                    throw new ApiException(400, "JSON 数组缺少逗号或右中括号（位置 " + (pos - 1) + "）");
                }
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (!isEnd()) {
                char ch = input.charAt(pos++);
                if (ch == '"') {
                    return sb.toString();
                }
                if (ch == '\\') {
                    if (isEnd()) {
                        throw new ApiException(400, "JSON 字符串转义不完整");
                    }
                    char esc = input.charAt(pos++);
                    switch (esc) {
                        case '"':  sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/':  sb.append('/'); break;
                        case 'b':  sb.append('\b'); break;
                        case 'f':  sb.append('\f'); break;
                        case 'n':  sb.append('\n'); break;
                        case 'r':  sb.append('\r'); break;
                        case 't':  sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 > input.length()) {
                                throw new ApiException(400, "JSON Unicode 转义长度不足");
                            }
                            String hex = input.substring(pos, pos + 4);
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException e) {
                                throw new ApiException(400, "JSON Unicode 转义无效: \\u" + hex);
                            }
                            pos += 4;
                            break;
                        default:
                            throw new ApiException(400, "JSON 不支持的转义字符: \\" + esc);
                    }
                } else {
                    sb.append(ch);
                }
            }
            throw new ApiException(400, "JSON 字符串缺少结束双引号");
        }

        private Object parseLiteral(String literal, Object value) {
            if (!input.startsWith(literal, pos)) {
                throw new ApiException(400, "JSON 关键字格式错误（位置 " + pos + "）");
            }
            pos += literal.length();
            return value;
        }

        private Number parseNumber() {
            int start = pos;
            if (input.charAt(pos) == '-') {
                pos++;
            }
            while (!isEnd() && Character.isDigit(input.charAt(pos))) {
                pos++;
            }
            boolean isDecimal = false;
            if (!isEnd() && input.charAt(pos) == '.') {
                isDecimal = true;
                pos++;
                if (isEnd() || !Character.isDigit(input.charAt(pos))) {
                    throw new ApiException(400, "JSON 数字小数点后缺少数字（位置 " + pos + "）");
                }
                while (!isEnd() && Character.isDigit(input.charAt(pos))) {
                    pos++;
                }
            }
            if (!isEnd() && (input.charAt(pos) == 'e' || input.charAt(pos) == 'E')) {
                isDecimal = true;
                pos++;
                if (!isEnd() && (input.charAt(pos) == '+' || input.charAt(pos) == '-')) {
                    pos++;
                }
                if (isEnd() || !Character.isDigit(input.charAt(pos))) {
                    throw new ApiException(400, "JSON 数字指数部分缺少数字（位置 " + pos + "）");
                }
                while (!isEnd() && Character.isDigit(input.charAt(pos))) {
                    pos++;
                }
            }
            String numStr = input.substring(start, pos);
            try {
                return isDecimal ? new BigDecimal(numStr) : Long.parseLong(numStr);
            } catch (NumberFormatException e) {
                return new BigDecimal(numStr);
            }
        }

        private void expect(char expected) {
            if (isEnd() || input.charAt(pos) != expected) {
                throw new ApiException(400, "JSON 缺少预期字符 '" + expected + "'（位置 " + pos + "）");
            }
            pos++;
        }
    }
}
