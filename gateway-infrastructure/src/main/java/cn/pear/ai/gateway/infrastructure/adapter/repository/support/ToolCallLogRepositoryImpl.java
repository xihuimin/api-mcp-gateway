package cn.pear.ai.gateway.infrastructure.adapter.repository.support;

import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallAudit;
import cn.pear.ai.gateway.domain.support.adapter.repository.ToolCallLogRepository;
import cn.pear.ai.gateway.infrastructure.dao.mapper.support.ToolCallLogMapper;
import cn.pear.ai.gateway.infrastructure.dao.po.support.ToolCallLogPO;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 记录脱敏的工具调用审计。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Repository
@RequiredArgsConstructor
public class ToolCallLogRepositoryImpl implements ToolCallLogRepository {
    private static final int MAX_REQUEST_BYTES = 4096;
    private static final String OMITTED = "{\"omitted\":true}";
    private final ToolCallLogMapper toolCallLogMapper;
    private final ObjectMapper json;

    @Override
    public void audit(ToolCallAudit entry) {
        toolCallLogMapper.audit(
                ToolCallLogPO.builder()
                        .traceId(entry.traceId())
                        .gatewayId(entry.gatewayId())
                        .userId(entry.userId())
                        .apiKeyId(entry.keyId())
                        .toolId(entry.toolId())
                        .toolName(entry.toolName())
                        .status(entry.status().name())
                        .errorCode(entry.errorCode())
                        .httpStatus(entry.httpStatus())
                        .costTimeMs(entry.elapsedMs())
                        .requestArgs(requestJson(entry.requestArguments()))
                        .responseData(entry.responseLength() == null
                                ? null : "{\"textLength\":" + entry.responseLength() + "}")
                        .build());
    }

    private String requestJson(Map<String, Object> arguments) {
        if (arguments == null) {
            return null;
        }
        try {
            byte[] encoded = json.writeValueAsBytes(arguments);
            return encoded.length <= MAX_REQUEST_BYTES ? new String(encoded, StandardCharsets.UTF_8) : OMITTED;
        } catch (JsonProcessingException invalid) {
            return OMITTED;
        }
    }
}
