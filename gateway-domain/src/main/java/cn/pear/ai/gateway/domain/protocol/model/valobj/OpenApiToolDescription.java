package cn.pear.ai.gateway.domain.protocol.model.valobj;

import java.util.List;
import java.util.Locale;

public record OpenApiToolDescription(String summary, String description) {
    public String original(String method, String path) {
        return List.of(summary, description).stream()
                .filter(s -> !s.isBlank())
                .distinct()
                .reduce((a, b) -> a + "\n" + b)
                .orElse(method.toUpperCase(Locale.ROOT) + " " + path);
    }
}
