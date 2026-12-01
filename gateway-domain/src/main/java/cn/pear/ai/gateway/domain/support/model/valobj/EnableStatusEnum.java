package cn.pear.ai.gateway.domain.support.model.valobj;

/**
 * 管理端用于设置网关、来源和工具的启用状态。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public enum EnableStatusEnum {
    /** 停用目标资源。 */
    DISABLED(EnableStatusEnum.DISABLED_CODE),
    /** 启用目标资源。 */
    ENABLED(EnableStatusEnum.ENABLED_CODE);

    public static final int DISABLED_CODE = 0;
    public static final int ENABLED_CODE = 1;

    private final int code;

    EnableStatusEnum(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    /**
     * 将管理端提交的数字转换为启用状态。
     *
     * @param code 管理端请求中的状态值
     * @return 对应的启用状态
     * @throws IllegalArgumentException 状态值超出启停范围时抛出
     */
    public static EnableStatusEnum fromCode(int code) {
        return switch (code) {
            case DISABLED_CODE -> DISABLED;
            case ENABLED_CODE -> ENABLED;
            default -> throw new IllegalArgumentException("Invalid enable status");
        };
    }
}
