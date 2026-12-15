package com.prism.core.space;

import com.prism.core.meta.SequentialMetaBuilder;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.FragmentMeta;
import com.prism.sdk.spi.SpaceRouter;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 集合型空间（数据一体）：data 为单个 Set，按 payload 去重，meta 携带 {@code size + 1} 作为 index。
 *
 * <p>取回片段时以 index（Set 位序）定位；后到的重复 payload 不新增数据。</p>
 */
public class SetSpace extends AbstractSpace<SetSpace> {

    public SetSpace(String code) {
        this(code, code);
    }

    public SetSpace(String code, String namespace) {
        super(code, namespace, new SequentialMetaBuilder());
        resetData();
    }

    public SetSpace(String code, String namespace, com.prism.sdk.spi.FragmentMetaBuilder metaBuilder) {
        super(code, namespace, metaBuilder);
        resetData();
    }

    @Override
    protected void resetData() {
        data = new LinkedHashSet<Object>();
    }

    @SuppressWarnings("unchecked")
    private Set<Object> set() {
        return (Set<Object>) data;
    }

    @Override
    public synchronized RouterResult push(SpaceRouter router, SpaceFragment fragment) {
        return super.push(router, fragment);
    }

    @Override
    protected List<FragmentMeta> store(FragmentMeta base, Object payload) {
        if (set().contains(payload)) {
            return List.of();
        }
        int index = set().size() + 1;
        set().add(payload);
        return List.of(base.withAttribute("index", index));
    }

    @Override
    protected Object read(FragmentMeta meta) {
        int index = intAttribute(meta, "index");
        if (index <= 0) {
            return null;
        }
        int position = index - 1;
        int cursor = 0;
        for (Object item : set()) {
            if (cursor++ == position) {
                return item;
            }
        }
        return null;
    }

    public Set<Object> items() {
        return java.util.Collections.unmodifiableSet(set());
    }
}
