package cn.pear.ai.gateway.infrastructure.dao;

import cn.pear.ai.gateway.domain.protocol.model.valobj.BindingSerialization;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBinding;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBindingLocationEnum;
import cn.pear.ai.gateway.infrastructure.dao.po.protocol.RequestBindingPO;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class PublicationJson {
    private final ObjectMapper objectMapper;

    public PublicationJson(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<ToolBinding> bindings(List<RequestBindingPO> rows) {
        return rows.stream().map(row -> new ToolBinding(row.getArgumentPath(),
                ToolBindingLocationEnum.valueOf(row.getLocation()), row.getDestination(),
                binding(row.getSerialization()))).toList();
    }

    public BindingSerialization binding(String value) {
        if (value == null || value.isBlank()) {
            return BindingSerialization.DEFAULT;
        }
        try {
            var fields = objectMapper.readTree(value);
            String style = fields.path("style").asText(null);
            Boolean explode = fields.has("explode")
                    ? fields.path("explode").asBoolean(style == null || "form".equals(style))
                    : null;
            return new BindingSerialization(style, explode, fields.path("mediaType").asText(null));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Invalid stored query array serialization", e);
        }
    }

    public String serialization(BindingSerialization binding) {
        Map<String, Object> fields = new java.util.LinkedHashMap<>();
        if (binding.style() != null) {
            fields.put("style", binding.style());
        }
        if (binding.explode() != null) {
            fields.put("explode", binding.explode());
        }
        if (binding.mediaType() != null) {
            fields.put("mediaType", binding.mediaType());
        }
        return fields.isEmpty() ? null : json(fields);
    }

    public String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not encode publication", e);
        }
    }

    public Map<String, Object> object(String value) {
        try {
            return value == null
                    ? Map.of()
                    : objectMapper.readValue(value, new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Invalid stored publication", e);
        }
    }
}
