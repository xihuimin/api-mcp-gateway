package cn.pear.ai.gateway.domain.protocol.model.valobj;

import java.util.Map;

public record SourcePublication(
        String gateway, String code, String name, String formatVersion,
        byte[] content, byte[] contentHash, Map<String, Object> options) {}
