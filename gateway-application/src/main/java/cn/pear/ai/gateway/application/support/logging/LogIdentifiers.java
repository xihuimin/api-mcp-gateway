package cn.pear.ai.gateway.application.support.logging;

import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeyFormat;

import java.util.regex.Pattern;

public final class LogIdentifiers {
    private LogIdentifiers() {}

    private static final Pattern LOGGABLE_IDENTIFIER = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    public static String safe(String value) {
        return value != null
                        && LOGGABLE_IDENTIFIER.matcher(value).matches()
                        && !ApiKeyFormat.appearsIn(value)
                ? value
                : null;
    }
}
