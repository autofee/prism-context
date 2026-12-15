package com.prism.core.spi;

import com.prism.sdk.spi.ContextSpace;
import com.prism.sdk.spi.SpaceComponent;

/**
 * 组件空间：把某个 SpaceComponent 适配为可挂载的空间插槽。
 *
 * <p>由 pack 空间动态 attach/detach，主空间无需感知具体组件类型。</p>
 */
public interface ComponentSpace extends ContextSpace {

    /** 本空间承载的组件。 */
    SpaceComponent component();

    /** 是否消费该片段，默认全收；子类可覆盖做类型过滤。 */
    default boolean accepts(com.prism.sdk.model.SpaceFragment fragment) {
        return fragment != null;
    }
}
