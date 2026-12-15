package com.prism.sdk.spi;

import java.util.List;
import java.util.Map;

/** 片段元数据契约：片段身份证 + 所属空间元数据。 */
public interface FragmentMeta extends Meta {

    SpaceMeta space();

    String dataId();

    String sourceId();

    String tag();

    long timestamp();

    int ttl();

    double confidence();

    boolean broadcastable();

    List<String> processedBy();

    /** 轻量扩展属性；值为 Object，避免反复 String 转换。 */
    Map<String, Object> attributes();

    FragmentMeta withTtl(int ttl);

    FragmentMeta withConfidence(double confidence);

    FragmentMeta withBroadcastable(boolean value);

    FragmentMeta withAttribute(String key, Object value);

    FragmentMeta markProcessed(String code);

    FragmentMeta decrementTtl();

    default boolean isProcessedBy(String code) {
        return processedBy().contains(code);
    }
}
