package com.prism.core.space;

import com.prism.core.meta.SequentialMetaBuilder;
import com.prism.core.model.Fragments;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.SpaceRouter;

import java.util.Collection;
import java.util.List;

/** 列表型空间：按到达顺序保存片段，Collection 载荷逐项展开。 */
public class ListHoldSpace extends AbstractHoldSpace<ListHoldSpace> {

    public ListHoldSpace(String code) {
        super(code, code, new SequentialMetaBuilder());
    }

    public ListHoldSpace(String code, String namespace) {
        super(code, namespace, new SequentialMetaBuilder());
    }

    public ListHoldSpace(String code, String namespace, com.prism.sdk.spi.FragmentMetaBuilder metaBuilder) {
        super(code, namespace, metaBuilder);
    }

    @Override
    public RouterResult push(SpaceRouter router, SpaceFragment fragment) {
        if (fragment == null) {
            return RouterResult.none();
        }
        if (isReadOnly()) {
            return RouterResult.failed("read-only space: " + code());
        }
        if (fragment.payload() instanceof Collection<?> collection) {
            for (Object item : collection) {
                fragments.add(buildMeta(Fragments.of(meta(), nextId(), "space", "ITEM", item))
                        .markProcessed(code()));
            }
        } else {
            fragments.add(buildMeta(fragment).markProcessed(code()));
        }
        return RouterResult.ok(buildMeta(fragment).markProcessed(code()));
    }

    private String nextId() {
        return "item-" + fragments.size();
    }

    /** 载荷列表，忽略 meta。 */
    public List<Object> items() {
        return fragments.stream().map(SpaceFragment::payload).toList();
    }
}
