package cn.pear.ai.gateway.domain.protocol.model.valobj;

import java.util.Map;

public record StoredSourcePublication(
        long sourceId, String name, byte[] contentHash, Map<String, Object> options) {}
