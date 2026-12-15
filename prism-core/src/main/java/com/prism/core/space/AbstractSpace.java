package com.prism.core.space;

import com.prism.core.meta.FragmentMetaBuilderRegistry;
import com.prism.core.model.DefaultFragmentMeta;
import com.prism.core.model.DefaultSpaceMeta;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceQueryRouter;
import com.prism.sdk.spi.ContextSpace;
import com.prism.sdk.spi.FragmentMeta;
import com.prism.sdk.spi.FragmentMetaBuilder;
import com.prism.sdk.spi.SpaceMeta;
import com.prism.sdk.spi.SpaceRouter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 数据一体型空间基类：片段数据集中存放在单个 {@code data} 中，元数据独立存放在 {@code metas}。
 *
 * <p>与 {@link AbstractHoldSpace} 相对：这里不堆叠 SpaceFragment，而是「数据一体 + 元数据分离」，
 * 由每个 meta 携带的定位信息（如 start/length、key）从 data 中取回片段内容。
 * 适合一次生成、反复按位置捞取的场景。</p>
 */
public abstract class AbstractSpace<S extends AbstractSpace<S>> implements ContextSpace {

    private final String code;
    private final String namespace;
    private final SpaceMeta meta;
    private final FragmentMetaBuilder metaBuilder;
    private int rank;
    private boolean readOnly;

    /** 元数据存储：与数据主体分离。 */
    protected final List<FragmentMeta> metas = new ArrayList<>();
    /** 数据主体：所有片段内容集中于此，由子类定义具体类型。 */
    protected Object data;

    protected AbstractSpace(String code) {
        this(code, code, null);
    }

    protected AbstractSpace(String code, String namespace) {
        this(code, namespace, null);
    }

    protected AbstractSpace(String code, String namespace, FragmentMetaBuilder metaBuilder) {
        this.code = Objects.requireNonNull(code, "code");
        this.namespace = namespace == null || namespace.isBlank() ? code : namespace;
        this.meta = DefaultSpaceMeta.of(code);
        this.metaBuilder = metaBuilder == null
                ? new FragmentMetaBuilderRegistry().first()
                : metaBuilder;
    }

    @SuppressWarnings("unchecked")
    protected S self() {
        return (S) this;
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public String namespace() {
        return namespace;
    }

    @Override
    public int rank() {
        return rank;
    }

    @Override
    public boolean isReadOnly() {
        return readOnly;
    }

    public SpaceMeta meta() {
        return meta;
    }

    public FragmentMetaBuilder metaBuilder() {
        return metaBuilder;
    }

    /** 数据主体；供 codec 压缩/释放与返回上级棱镜使用。 */
    public Object data() {
        return data;
    }

    public S rank(int rank) {
        this.rank = rank;
        return self();
    }

    public S readOnly(boolean readOnly) {
        this.readOnly = readOnly;
        return self();
    }

    /** 补全片段身份，供子类 push 使用。 */
    protected FragmentMeta buildMeta(SpaceFragment fragment) {
        if (fragment == null) {
            return null;
        }
        FragmentMeta built = metaBuilder.buildMeta(fragment, meta);
        return built == null ? fragment.meta() : built;
    }

    /**
     * 数据写入：把 payload 写入 {@link #data}，并给 meta 附加定位信息。
     * 默认实现在 payload 为 Map / List / Collection 时逐项展开为独立 meta。
     */
    protected List<FragmentMeta> store(FragmentMeta base, Object payload) {
        FragmentMeta located = locate(base, payload);
        return List.of(located);
    }

    /** 给 meta 附加定位信息（如 start/length、key），由子类覆盖。 */
    protected FragmentMeta locate(FragmentMeta base, Object payload) {
        return base;
    }

    /** 按 meta 从 {@link #data} 中取回内容，由子类覆盖。 */
    protected Object read(FragmentMeta meta) {
        return null;
    }

    @Override
    public RouterResult push(SpaceRouter router, SpaceFragment fragment) {
        if (fragment == null) {
            return RouterResult.none();
        }
        if (readOnly) {
            return RouterResult.failed("read-only space: " + code);
        }
        FragmentMeta base = buildMeta(fragment);
        if (base == null) {
            return RouterResult.failed("cannot build meta: " + code);
        }
        List<FragmentMeta> stored = store(base.markProcessed(code), fragment.payload());
        for (FragmentMeta entry : stored) {
            metas.add(entry);
        }
        return stored.size() == 1
                ? RouterResult.ok(SpaceFragment.of(stored.get(0), fragment.payload()))
                : RouterResult.ok();
    }

    @Override
    public RouterResult pull(SpaceRouter router) {
        SpaceQueryRouter query = router instanceof SpaceQueryRouter q ? q : SpaceQueryRouter.all();
        List<SpaceFragment> matched = new ArrayList<>();
        for (FragmentMeta entry : metas) {
            SpaceFragment fragment = SpaceFragment.of(entry, read(entry));
            if (!matches(fragment, query)) {
                continue;
            }
            matched.add(fragment);
            if (query.limit() > 0 && matched.size() >= query.limit()) {
                break;
            }
        }
        return RouterResult.ok(matched);
    }

    private boolean matches(SpaceFragment fragment, SpaceQueryRouter query) {
        FragmentMeta meta = fragment.meta();
        if (query.id() != null && !query.id().isBlank() && !query.id().equals(meta.dataId())) {
            return false;
        }
        if (!query.tags().isEmpty() && !query.tags().contains(meta.tag())) {
            return false;
        }
        String keyword = query.keyword();
        if (keyword != null && !keyword.isBlank()) {
            String lower = keyword.toLowerCase();
            String haystack = String.valueOf(fragment.payload()).toLowerCase()
                    + " " + meta.dataId().toLowerCase()
                    + " " + meta.tag().toLowerCase();
            if (!haystack.contains(lower)) {
                return false;
            }
        }
        return query.filters().entrySet().stream().allMatch(entry ->
                entry.getValue() == null
                        ? meta.attributes().containsKey(entry.getKey())
                        : String.valueOf(entry.getValue()).equals(meta.attributes().get(entry.getKey())));
    }

    /** 全部片段快照：meta 与从 data 取回的 payload 重新组装。 */
    public List<SpaceFragment> fragments() {
        List<SpaceFragment> out = new ArrayList<>();
        for (FragmentMeta entry : metas) {
            out.add(SpaceFragment.of(entry, read(entry)));
        }
        return List.copyOf(out);
    }

    public List<FragmentMeta> metas() {
        return List.copyOf(metas);
    }

    /** 从 attributes 读取整数定位值，不存在或非数值时返回 -1。 */
    protected static int intAttribute(FragmentMeta meta, String key) {
        Object value = meta.attributes().get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value == null) {
            return -1;
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** 清空：子类需同时重置 data 主体。 */
    public void clear() {
        metas.clear();
        resetData();
    }

    protected void resetData() {
        data = null;
    }

    protected FragmentMeta metaWithDataId(String dataId) {
        return new DefaultFragmentMeta(meta, dataId, code, "ENTRY",
                System.currentTimeMillis(), 3, 1.0d, false, List.of(code), java.util.Map.of());
    }
}
