package com.prism.core.space.component;

import com.prism.core.meta.FragmentMetaBuilderRegistry;
import com.prism.core.spi.ComponentSpace;
import com.prism.core.space.AbstractHoldSpace;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.FragmentMetaBuilder;
import com.prism.sdk.spi.SpaceComponent;
import com.prism.sdk.spi.SpaceRouter;

import java.util.Objects;

/**
 * 组件空间基类：持有 SpaceComponent，作为可挂载子空间接入 pack。
 *
 * <p>代码的 code 默认取组件 code，便于按组件身份 attach/detach。</p>
 */
public abstract class AbstractComponentSpace<S extends AbstractComponentSpace<S>>
        extends AbstractHoldSpace<S> implements ComponentSpace {

    private final SpaceComponent component;

    protected AbstractComponentSpace(SpaceComponent component) {
        this(component, null);
    }

    protected AbstractComponentSpace(SpaceComponent component, FragmentMetaBuilder metaBuilder) {
        super(requireCode(component), requireCode(component),
                metaBuilder == null ? new FragmentMetaBuilderRegistry().first() : metaBuilder);
        this.component = component;
    }

    @Override
    public SpaceComponent component() {
        return component;
    }

    @Override
    public RouterResult push(SpaceRouter router, SpaceFragment fragment) {
        if (!accepts(fragment)) {
            return RouterResult.none(fragment);
        }
        return super.push(router, fragment);
    }

    private static String requireCode(SpaceComponent component) {
        Objects.requireNonNull(component, "component");
        return component.code();
    }
}
