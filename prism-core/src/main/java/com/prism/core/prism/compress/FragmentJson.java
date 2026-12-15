package com.prism.core.prism.compress;

import com.prism.core.model.DefaultFragmentMeta;
import com.prism.core.model.DefaultSpaceMeta;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.FragmentMeta;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** SpaceFragment 与 JSON-friendly Map 互转，供 FragmentCodec / StreamCodec 共用。 */
public final class FragmentJson {

    private FragmentJson() {
    }

    public static Map<String, Object> toMap(SpaceFragment fragment) {
        FragmentMeta meta = fragment.meta();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("spaceCode", meta.space().code());
        out.put("spaceName", meta.space().name());
        out.put("spaceNamespace", meta.space().namespace());
        out.put("spaceRank", meta.space().rank());
        out.put("spaceReadonly", meta.space().readonly());
        out.put("dataId", meta.dataId());
        out.put("sourceId", meta.sourceId());
        out.put("tag", meta.tag());
        out.put("timestamp", meta.timestamp());
        out.put("ttl", meta.ttl());
        out.put("confidence", meta.confidence());
        out.put("broadcastable", meta.broadcastable());
        out.put("processedBy", new ArrayList<>(meta.processedBy()));
        out.put("attributes", new LinkedHashMap<>(meta.attributes()));

        Object payload = fragment.payload();
        if (payload instanceof byte[] bytes) {
            out.put("kind", "bytes");
            out.put("payload", Base64.getEncoder().encodeToString(bytes));
        } else if (payload instanceof Map<?, ?> || payload instanceof List<?>) {
            out.put("kind", "json");
            out.put("payload", payload);
        } else {
            out.put("kind", "text");
            out.put("payload", payload == null ? null : String.valueOf(payload));
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    public static SpaceFragment fromMap(Object value) {
        Map<String, Object> map = (Map<String, Object>) value;
        DefaultSpaceMeta space = new DefaultSpaceMeta(
                str(map.get("spaceCode")),
                str(map.get("spaceName")),
                str(map.get("spaceNamespace")),
                num(map.get("spaceRank")).intValue(),
                Boolean.TRUE.equals(map.get("spaceReadonly")));
        Object processed = map.get("processedBy");
        List<String> processedBy = processed instanceof List<?> list
                ? list.stream().map(String::valueOf).toList()
                : List.of();
        Object attrs = map.get("attributes");
        Map<String, Object> attributes = new LinkedHashMap<>();
        if (attrs instanceof Map<?, ?> attributeMap) {
            attributeMap.forEach((k, v) -> attributes.put(String.valueOf(k), v));
        }
        FragmentMeta meta = new DefaultFragmentMeta(
                space,
                str(map.get("dataId")),
                str(map.get("sourceId")),
                str(map.get("tag")),
                num(map.get("timestamp")).longValue(),
                num(map.get("ttl")).intValue(),
                map.get("confidence") instanceof Number c ? c.doubleValue() : 1.0d,
                Boolean.TRUE.equals(map.get("broadcastable")),
                processedBy,
                attributes);
        return SpaceFragment.of(meta, readPayload(map));
    }

    private static Object readPayload(Map<String, Object> map) {
        Object payload = map.get("payload");
        String kind = str(map.get("kind"));
        return switch (kind) {
            case "bytes" -> payload == null ? new byte[0] : Base64.getDecoder().decode(String.valueOf(payload));
            case "json" -> payload;
            default -> payload == null ? null : String.valueOf(payload);
        };
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static Number num(Object value) {
        return value instanceof Number n ? n : 0;
    }
}
