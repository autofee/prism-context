package com.prism.core.space;

import com.prism.core.meta.SequentialMetaBuilder;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.FragmentMeta;
import com.prism.sdk.spi.SpaceRouter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 映射型空间（数据一体）：data 为单个 Map，meta 携带 {@code prefix + "." + key}。
 *
 * <p>Map 载荷按 entry 展开，键作为 dataId；读取时以带前缀的 key 定位。</p>
 */
public class MapSpace extends AbstractSpace<MapSpace> {

    public MapSpace(String code) {
        this(code, code);
    }

    public MapSpace(String code, String namespace) {
        super(code, namespace, new SequentialMetaBuilder());
        resetData();
    }

    public MapSpace(String code, String namespace, com.prism.sdk.spi.FragmentMetaBuilder metaBuilder) {
        super(code, namespace, metaBuilder);
        resetData();
    }

    @Override
    protected void resetData() {
        data = new LinkedHashMap<String, Object>();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map() {
        return (Map<String, Object>) data;
    }

    private String qualifiedKey(String key) {
        return metaBuilder().prefix() + "." + key;
    }

    @Override
    public synchronized RouterResult push(SpaceRouter router, SpaceFragment fragment) {
        return super.push(router, fragment);
    }

    @Override
    protected List<FragmentMeta> store(FragmentMeta base, Object payload) {
        if (payload instanceof Map<?, ?> map) {
            List<FragmentMeta> out = new ArrayList<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                out.add(locate(metaWithDataId(String.valueOf(entry.getKey())), entry.getValue()));
            }
            return out;
        }
        return List.of(locate(base, payload));
    }

    @Override
    protected FragmentMeta locate(FragmentMeta base, Object payload) {
        String key = qualifiedKey(base.dataId());
        map().put(key, payload);
        return base.withAttribute("key", key);
    }

    @Override
    protected Object read(FragmentMeta meta) {
        Object key = meta.attributes().get("key");
        if (key == null) {
            key = qualifiedKey(meta.dataId());
        }
        return map().get(String.valueOf(key));
    }

    /** 以 dataId 为键的载荷视图。 */
    public Map<String, Object> entries() {
        Map<String, Object> out = new LinkedHashMap<>();
        for (FragmentMeta meta : metas) {
            out.put(meta.dataId(), read(meta));
        }
        return out;
    }
}
