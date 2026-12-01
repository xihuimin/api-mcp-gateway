package cn.pear.ai.gateway.domain.protocol.model.valobj;

public record BindingSerialization(String style, Boolean explode, String mediaType) {
    public static final BindingSerialization DEFAULT = new BindingSerialization(null, null, null);

    public String queryStyle() {
        return style == null ? "form" : style;
    }

    public boolean queryExplode() {
        return explode == null ? "form".equals(queryStyle()) : explode;
    }
}
