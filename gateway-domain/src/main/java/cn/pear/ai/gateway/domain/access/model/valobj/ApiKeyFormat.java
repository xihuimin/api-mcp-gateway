package cn.pear.ai.gateway.domain.access.model.valobj;

import java.util.regex.Pattern;

/**
 * 定义网关生成的 API Key 格式，供生成及日志脱敏共用。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public final class ApiKeyFormat {
    public static final String PREFIX = "mcp_";
    public static final int RANDOM_BYTES = 32;
    private static final int ENCODED_LENGTH = (RANDOM_BYTES * 8 + 5) / 6;
    private static final Pattern FORMAT = Pattern.compile(
            Pattern.quote(PREFIX) + "[A-Za-z0-9_-]{" + ENCODED_LENGTH + "}");

    private ApiKeyFormat() {}

    /** 判断文本中是否出现完整的网关 API Key。 */
    public static boolean appearsIn(String value) {
        return FORMAT.matcher(value).find();
    }
}
