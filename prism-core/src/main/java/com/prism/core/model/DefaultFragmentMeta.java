package com.prism.core.model;

import com.prism.sdk.spi.FragmentMeta;
import com.prism.sdk.spi.SpaceMeta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** FragmentMeta 默认实现，全部更新方法返回新实例。 */
public record DefaultFragmentMeta(
        SpaceMeta space,
        String dataId,
        String sourceId,
        String tag,
        long timestamp,
        int ttl,
        double confidence,
        boolean broadcastable,
        List<String> processedBy,
        Map<String, Object> attributes) implements FragmentMeta {

    public DefaultFragmentMeta {
        processedBy = processedBy == null ? List.of() : List.copyOf(processedBy);
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
    }

    @Override
    public DefaultFragmentMeta withTtl(int ttl) {
        return new DefaultFragmentMeta(space, dataId, sourceId, tag, timestamp,
                ttl, confidence, broadcastable, processedBy, attributes);
    }

    @Override
    public DefaultFragmentMeta withConfidence(double confidence) {
        return new DefaultFragmentMeta(space, dataId, sourceId, tag, timestamp,
                ttl, confidence, broadcastable, processedBy, attributes);
    }

    @Override
    public DefaultFragmentMeta withBroadcastable(boolean value) {
        return new DefaultFragmentMeta(space, dataId, sourceId, tag, timestamp,
                ttl, confidence, value, processedBy, attributes);
    }

    @Override
    public DefaultFragmentMeta withAttribute(String key, Object value) {
        Map<String, Object> next = new LinkedHashMap<>(attributes);
        next.put(key, value);
        return new DefaultFragmentMeta(space, dataId, sourceId, tag, timestamp,
                ttl, confidence, broadcastable, processedBy, next);
    }

    @Override
    public DefaultFragmentMeta markProcessed(String code) {
        if (code == null || processedBy.contains(code)) {
            return this;
        }
        List<String> next = new ArrayList<>(processedBy);
        next.add(code);
        return new DefaultFragmentMeta(space, dataId, sourceId, tag, timestamp,
                ttl, confidence, broadcastable, next, attributes);
    }

    @Override
    public DefaultFragmentMeta decrementTtl() {
        return withTtl(Math.max(0, ttl - 1));
    }
}
