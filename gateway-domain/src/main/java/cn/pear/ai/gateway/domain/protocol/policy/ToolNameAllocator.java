package cn.pear.ai.gateway.domain.protocol.policy;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 统一工具名的长度、字符集和网关内冲突处理规则。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public final class ToolNameAllocator {
    private static final int MAX_LENGTH = 64;
    private static final Pattern UNSUPPORTED_CHARACTER = Pattern.compile("[^A-Za-z0-9_-]");
    private final Set<String> usedNames;
    private final Map<String, Integer> nextSuffixes = new HashMap<>();

    public ToolNameAllocator(Collection<String> existingNames) {
        usedNames = new HashSet<>(existingNames);
    }

    /** 将规范提供的名称转换为工具名候选。 */
    public static String normalize(String name) {
        return prefix(UNSUPPORTED_CHARACTER.matcher(name).replaceAll("_"), MAX_LENGTH);
    }

    /** 保留名称，冲突时截断前缀为数字后缀留出空间。 */
    public String reserve(String name) {
        String baseName = normalize(name);
        if (usedNames.add(baseName)) {
            return baseName;
        }
        int nextSuffix = nextSuffixes.getOrDefault(baseName, 2);
        while (true) {
            String suffix = "_" + nextSuffix++;
            String candidate = prefix(baseName, MAX_LENGTH - suffix.length()) + suffix;
            if (usedNames.add(candidate)) {
                nextSuffixes.put(baseName, nextSuffix);
                return candidate;
            }
        }
    }

    private static String prefix(String name, int maxLength) {
        return name.substring(0, Math.min(maxLength, name.length()));
    }
}
