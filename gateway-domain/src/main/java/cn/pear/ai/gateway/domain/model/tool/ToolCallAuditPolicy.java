package cn.pear.ai.gateway.domain.model.tool;

import cn.pear.ai.gateway.domain.model.access.ApiKeyFormat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 按部署配置采集调用内容，并在交给持久层前遮蔽敏感参数。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public record ToolCallAuditPolicy(boolean capturePayload) {
    private static final String REDACTED = "[REDACTED]";
    private static final int MAX_DEPTH = 12;
    private static final int MAX_ENTRIES = 64;
    private static final int MAX_TEXT_LENGTH = 256;
    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]");
    private static final Pattern SENSITIVE_NAME = Pattern.compile(
            "authorization|authentication|apikey|accesskey|privatekey|password|passwd|secret|token|credential"
                    + "|cookie|headers|sessionid|phonenumber|mobilephone|idcard|identitynumber");
    private static final Set<String> SENSITIVE_SHORT_NAMES = Set.of("auth", "xauth", "key", "pwd");
    private static final Pattern SENSITIVE_TEXT = Pattern.compile(
            "(?i)\\b(?:bearer|basic)\\s+[^\\s]+|https?://[^\\s/@]+@"
                    + "|\\b(?:authorization|cookie|x[-_]?api[-_]?key|password|access[-_]?token)\\s*[\"']?\\s*[:=]"
                    + "|(?<!\\d)(?:1[3-9]\\d{9}|\\d{17}[0-9x])(?!\\d)");

    /** 生成有界的请求参数副本，遮蔽头部、Cookie 和敏感字段。 */
    public Map<String, Object> requestArguments(Map<String, Object> arguments, List<ToolBinding> bindings) {
        if (!capturePayload || arguments == null) {
            return null;
        }
        Set<String> headerArguments = new HashSet<>();
        for (ToolBinding binding : bindings) {
            if (binding.location() == ToolBindingLocationEnum.HEADER
                    || binding.location() == ToolBindingLocationEnum.COOKIE) {
                headerArguments.add(binding.argumentPath().substring(1).replace("~1", "/").replace("~0", "~"));
            }
        }
        return new Redaction().object(arguments, headerArguments, 0);
    }

    /** 仅摘要成功响应的文本长度，以免记录下游回显的敏感值。 */
    public Integer responseLength(String responseText) {
        return capturePayload && responseText != null ? responseText.codePointCount(0, responseText.length()) : null;
    }

    private static boolean sensitiveText(String value) {
        return ApiKeyFormat.appearsIn(value) || SENSITIVE_TEXT.matcher(value).find();
    }

    /** 为单次脱敏限制遍历的字段和数组元素总数。 */
    private static final class Redaction {
        private int remaining = MAX_ENTRIES;

        private Map<String, Object> object(Map<?, ?> values, Set<String> headerArguments, int depth) {
            Map<String, Object> result = new LinkedHashMap<>();
            for (var field : values.entrySet()) {
                if (remaining == 0) {
                    break;
                }
                remaining--;
                if (!(field.getKey() instanceof String name)
                        || name.length() > MAX_TEXT_LENGTH || sensitiveText(name)) {
                    continue;
                }
                String normalized = NON_ALPHANUMERIC.matcher(name.toLowerCase(Locale.ROOT)).replaceAll("");
                boolean sensitive = headerArguments.contains(name) || SENSITIVE_SHORT_NAMES.contains(normalized)
                        || SENSITIVE_NAME.matcher(normalized).find();
                result.put(name, sensitive ? REDACTED : value(field.getValue(), depth + 1));
            }
            return result;
        }

        private Object value(Object value, int depth) {
            if (depth > MAX_DEPTH) {
                return REDACTED;
            }
            if (value instanceof Map<?, ?> fields) {
                return object(fields, Set.of(), depth);
            }
            if (value instanceof List<?> elements) {
                List<Object> result = new ArrayList<>();
                for (Object element : elements) {
                    if (remaining == 0) {
                        break;
                    }
                    remaining--;
                    result.add(value(element, depth + 1));
                }
                return result;
            }
            if (value instanceof String text) {
                return text.length() > MAX_TEXT_LENGTH || sensitiveText(text) ? REDACTED : text;
            }
            if (value instanceof Number number && sensitiveText(number.toString())) {
                return REDACTED;
            }
            return value == null || value instanceof Number || value instanceof Boolean ? value : REDACTED;
        }
    }
}
