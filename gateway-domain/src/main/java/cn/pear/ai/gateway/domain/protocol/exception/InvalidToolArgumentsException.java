package cn.pear.ai.gateway.domain.protocol.exception;

/**
 * 已定位的工具实参错误。消息仅含字段路径和修正提示，可直接返回给客户端。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public class InvalidToolArgumentsException extends IllegalArgumentException {
    public InvalidToolArgumentsException(String message) {
        super(message);
    }
}
