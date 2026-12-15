package com.prism.core.space;

import com.prism.core.spi.ComponentSpace;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.ContextSpace;
import com.prism.sdk.spi.SpaceRouter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 组合空间：一个 main space 加一组可动态挂载/卸载的 ComponentSpace 子空间。
 *
 * <p>主空间代码无需感知组件；push 时主空间与接受该片段的子空间各自处理，
 * pull 汇总全部结果。子空间按 component.code() 去重，卸载按同一 code。</p>
 */
public abstract class AbstractPackSpace<S extends AbstractPackSpace<S>> implements ContextSpace {

    private final String code;
    private final ContextSpace mainSpace;
    private final Map<String, ComponentSpace> subspaces = new ConcurrentHashMap<>();

    protected AbstractPackSpace(String code, ContextSpace mainSpace) {
        this.code = Objects.requireNonNull(code, "code");
        this.mainSpace = Objects.requireNonNull(mainSpace, "mainSpace");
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
        return mainSpace.namespace();
    }

    public ContextSpace mainSpace() {
        return mainSpace;
    }

    /** 挂载组件子空间；同 code 的已挂载组件会被替换。 */
    public S attach(ComponentSpace subspace) {
        if (subspace != null) {
            subspaces.put(subspace.component().code(), subspace);
        }
        return self();
    }

    /** 按组件 code 卸载子空间。 */
    public S detach(String componentCode) {
        if (componentCode != null) {
            subspaces.remove(componentCode);
        }
        return self();
    }

    public boolean isAttached(String componentCode) {
        return componentCode != null && subspaces.containsKey(componentCode);
    }

    public List<ComponentSpace> subspaces() {
        return List.copyOf(subspaces.values());
    }

    @Override
    public RouterResult push(SpaceRouter router, SpaceFragment fragment) {
        List<RouterResult> results = new ArrayList<>();
        results.add(mainSpace.push(router, fragment));
        for (ComponentSpace subspace : subspaces.values()) {
            if (subspace.accepts(fragment)) {
                results.add(subspace.push(router, fragment));
            }
        }
        return RouterResult.merge(results.toArray(new RouterResult[0]));
    }

    @Override
    public RouterResult pull(SpaceRouter router) {
        List<RouterResult> results = new ArrayList<>();
        results.add(mainSpace.pull(router));
        for (ComponentSpace subspace : subspaces.values()) {
            results.add(subspace.pull(router));
        }
        return RouterResult.merge(results.toArray(new RouterResult[0]));
    }

    /** 清空主空间与全部子空间。 */
    public void clear() {
        if (mainSpace instanceof com.prism.core.space.AbstractHoldSpace<?> hold) {
            hold.clear();
        }
        for (ComponentSpace subspace : subspaces.values()) {
            if (subspace instanceof com.prism.core.space.AbstractHoldSpace<?> hold) {
                hold.clear();
            }
        }
    }
}
