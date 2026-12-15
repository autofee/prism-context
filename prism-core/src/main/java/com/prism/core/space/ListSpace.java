package com.prism.core.space;

import com.prism.core.meta.SequentialMetaBuilder;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.FragmentMeta;
import com.prism.sdk.spi.SpaceRouter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 列表型空间（数据一体）：data 为单个 List，meta 携带 index，按 index 取回片段。
 *
 * <p>Collection 载荷逐项展开为多条 meta，index 为 List 下标。</p>
 */
public class ListSpace extends AbstractSpace<ListSpace> {

    public ListSpace(String code) {
        this(code, code);
    }

    public ListSpace(String code, String namespace) {
        super(code, namespace, new SequentialMetaBuilder());
        resetData();
    }

    public ListSpace(String code, String namespace, com.prism.sdk.spi.FragmentMetaBuilder metaBuilder) {
        super(code, namespace, metaBuilder);
        resetData();
    }

    @Override
    protected void resetData() {
        data = new ArrayList<Object>();
    }

    @SuppressWarnings("unchecked")
    private List<Object> list() {
        return (List<Object>) data;
    }

    @Override
    public synchronized RouterResult push(SpaceRouter router, SpaceFragment fragment) {
        return super.push(router, fragment);
    }

    @Override
    protected List<FragmentMeta> store(FragmentMeta base, Object payload) {
        if (payload instanceof Collection<?> collection) {
            List<FragmentMeta> out = new ArrayList<>();
            int i = 0;
            for (Object item : collection) {
                out.add(locate(metaWithDataId("item-" + i++), item));
            }
            return out;
        }
        return List.of(locate(base, payload));
    }

    @Override
    protected FragmentMeta locate(FragmentMeta base, Object payload) {
        int index = list().size();
        list().add(payload);
        return base.withAttribute("index", index);
    }

    @Override
    protected Object read(FragmentMeta meta) {
        int index = intAttribute(meta, "index");
        List<Object> items = list();
        return index >= 0 && index < items.size() ? items.get(index) : null;
    }

    /** 按区间切片，返回 [from, to) 的载荷列表。 */
    public List<Object> slice(int from, int to) {
        List<Object> items = list();
        int start = Math.max(0, Math.min(from, items.size()));
        int end = Math.max(start, Math.min(to, items.size()));
        return List.copyOf(items.subList(start, end));
    }

    public List<Object> items() {
        return List.copyOf(list());
    }
}
