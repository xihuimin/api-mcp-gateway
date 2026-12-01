package cn.pear.ai.gateway.domain.mcp.model.valobj;

public record McpDispatchResult(Status status, Object reply, String newSessionId) {
    public enum Status {
        REPLY,
        SESSION_REQUIRED,
        UNEXPECTED_CLIENT_RESPONSE
    }
}
