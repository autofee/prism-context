package com.prism.core.meta;

import com.prism.core.model.DefaultFragmentMeta;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.FragmentMeta;
import com.prism.sdk.spi.FragmentMetaBuilder;
import com.prism.sdk.spi.SpaceMeta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * FragmentMetaBuilder 基类：实现 fill-if-absent，子类只决定 dataId 的生成策略。
 *
 * <p>已有身份字段（dataId / sourceId / tag / timestamp / processedBy / attributes）一律保留，
 * 只补空字段；space 始终以目标空间的 meta 为准。</p>
 */
public abstract class AbstractFragmentMetaBuilder implements FragmentMetaBuilder {

    private final String code;
    private final int order;
    private final String prefix;

    protected AbstractFragmentMetaBuilder(String code, int order, String prefix) {
        this.code = code;
        this.order = order;
        this.prefix = prefix == null ? "" : prefix;
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public int order() {
        return order;
    }

    /** dataId 前缀，可配置。 */
    public String prefix() {
        return prefix;
    }

    @Override
    public FragmentMeta buildMeta(SpaceFragment fragment, SpaceMeta spaceMeta) {
        if (fragment == null || spaceMeta == null) {
            return null;
        }
        FragmentMeta source = fragment.meta();
        if (source != null && hasText(source.dataId())) {
            return source;
        }
        String dataId = hasText(source == null ? null : source.dataId())
                ? source.dataId()
                : prefix + generateDataId(fragment, spaceMeta);
        String sourceId = hasText(source == null ? null : source.sourceId())
                ? source.sourceId()
                : spaceMeta.code();
        String tag = hasText(source == null ? null : source.tag())
                ? source.tag()
                : "FRAGMENT";
        long timestamp = source != null && source.timestamp() > 0L
                ? source.timestamp()
                : System.currentTimeMillis();
        int ttl = source != null && source.ttl() > 0 ? source.ttl() : 3;
        double confidence = source != null && source.confidence() > 0.0d
                ? source.confidence()
                : 1.0d;
        boolean broadcastable = source != null && source.broadcastable();
        List<String> processedBy = source == null || source.processedBy() == null
                ? List.of()
                : new ArrayList<>(source.processedBy());
        Map<String, Object> attributes = source == null || source.attributes() == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(source.attributes());
        return new DefaultFragmentMeta(spaceMeta, dataId, sourceId, tag, timestamp,
                ttl, confidence, broadcastable, processedBy, attributes);
    }

    /** 生成 dataId；仅在来源片段未携带 dataId 时调用。 */
    protected abstract String generateDataId(SpaceFragment fragment, SpaceMeta spaceMeta);

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
