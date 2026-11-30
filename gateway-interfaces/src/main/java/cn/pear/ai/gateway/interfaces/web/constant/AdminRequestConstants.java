package cn.pear.ai.gateway.interfaces.web.constant;

/**
 * 管理端请求共用的网关配置长度约束。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public final class AdminRequestConstants {
    public static final int GATEWAY_NAME_MAX_LENGTH = 128;
    public static final int GATEWAY_DESCRIPTION_MAX_LENGTH = 512;
    public static final int SERVER_VERSION_MAX_LENGTH = 16;

    private AdminRequestConstants() {}
}
