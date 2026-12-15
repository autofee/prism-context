package com.prism.core.space;

import com.prism.core.meta.FragmentMetaBuilderRegistry;
import com.prism.core.model.DefaultSpaceMeta;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceQueryRouter;
import com.prism.sdk.spi.ContextSpace;
import com.prism.sdk.spi.FragmentMetaBuilder;
import com.prism.sdk.spi.SpaceMeta;
import com.prism.sdk.spi.SpaceRouter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 持有型空间基类：片段作为整体堆叠存储在 {@code List<SpaceFragment>} 中，不做分拆与合并。
 *
 * <p>适合需要频繁增删改的场景；一次性生成、反复读取且需要按区间捞取的空间
 * （如 StringSpace）不继承本类。</p>
 */
public abstract class AbstractHoldSpace<S extends AbstractHoldSpace<S>> implements ContextSpace {

    private final String code;
    private final String namespace;
    private final SpaceMeta meta;
    private final FragmentMetaBuilder metaBuilder;
    private int rank;
    private boolean readOnly;
    protected final List<SpaceFragment> fragments = new ArrayList<>();

    protected AbstractHoldSpace(String code) {
        this(code, code, null);
    }

    protected AbstractHoldSpace(String code, String namespace) {
        this(code, namespace, null);
    }

    protected AbstractHoldSpace(String code, String namespace, FragmentMetaBuilder metaBuilder) {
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

    /** 空间声明，供片段工厂使用。 */
    public SpaceMeta meta() {
        return meta;
    }

    public FragmentMetaBuilder metaBuilder() {
        return metaBuilder;
    }

    /** 补全片段身份，供各子类的 push 路径共用。 */
    protected SpaceFragment buildMeta(SpaceFragment fragment) {
        if (fragment == null) {
            return null;
        }
        com.prism.sdk.spi.FragmentMeta built = metaBuilder.buildMeta(fragment, meta);
        return built == null ? fragment : fragment.withMeta(built);
    }

    public S rank(int rank) {
        this.rank = rank;
        return self();
    }

    public S readOnly(boolean readOnly) {
        this.readOnly = readOnly;
        return self();
    }

    @Override
    public RouterResult push(SpaceRouter router, SpaceFragment fragment) {
        if (fragment == null) {
            return RouterResult.none();
        }
        if (readOnly) {
            return RouterResult.failed("read-only space: " + code);
        }
        SpaceFragment stored = buildMeta(fragment).markProcessed(code);
        fragments.add(stored);
        return RouterResult.ok(stored);
    }

    @Override
    public RouterResult pull(SpaceRouter router) {
        SpaceQueryRouter query = router instanceof SpaceQueryRouter q ? q : SpaceQueryRouter.all();
        return pull(query);
    }

    protected RouterResult pull(SpaceQueryRouter query) {
        List<SpaceFragment> matched = new ArrayList<>();
        for (SpaceFragment fragment : fragments) {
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
        var meta = fragment.meta();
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

    /** 全部片段快照，供 store.flush 读取。 */
    public List<SpaceFragment> fragments() {
        return List.copyOf(fragments);
    }

    /** 清空后由 store.load 重新灌入。 */
    public void clear() {
        fragments.clear();
    }
}
