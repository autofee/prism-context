package com.prism.core.space;

import com.prism.core.meta.SequentialMetaBuilder;
import com.prism.core.model.Fragments;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.SpaceRouter;

import java.util.LinkedHashMap;
import java.util.Map;

/** 映射型空间：payload 为 Map 时按 entry 展开为独立片段，键作为 dataId。 */
public class MapHoldSpace extends AbstractHoldSpace<MapHoldSpace> {

    public MapHoldSpace(String code) {
        super(code, code, new SequentialMetaBuilder());
    }

    public MapHoldSpace(String code, String namespace) {
        super(code, namespace, new SequentialMetaBuilder());
    }

    @Override
    public RouterResult push(SpaceRouter router, SpaceFragment fragment) {
        if (fragment == null) {
            return RouterResult.none();
        }
        if (isReadOnly()) {
            return RouterResult.failed("read-only space: " + code());
        }
        if (fragment.payload() instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = String.valueOf(entry.getKey());
                fragments.removeIf(existing -> key.equals(existing.meta().dataId()));
                fragments.add(buildMeta(Fragments.of(meta(), key, "space", "ENTRY", entry.getValue()))
                        .markProcessed(code()));
            }
        } else {
            fragments.add(buildMeta(fragment).markProcessed(code()));
        }
        return RouterResult.ok(buildMeta(fragment).markProcessed(code()));
    }

    /** 以 dataId 为键的载荷视图。 */
    public Map<String, Object> entries() {
        Map<String, Object> result = new LinkedHashMap<>();
        for (SpaceFragment fragment : fragments) {
            result.put(fragment.meta().dataId(), fragment.payload());
        }
        return result;
    }
}
