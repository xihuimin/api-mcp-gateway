package cn.pear.ai.gateway.domain.protocol.model.valobj;

import java.util.List;
import java.util.Locale;

public record OpenApiToolDescription(String summary, String description) {
    public String original(String method, String path) {
        return List.of(summary, description).stream()
                .filter(text -> !text.isBlank())
                .distinct()
                .reduce((first, second) -> first + "\n" + second)
                .orElse(method.toUpperCase(Locale.ROOT) + " " + path);
    }
}
