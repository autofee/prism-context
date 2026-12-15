package com.prism.sdk.spi;

import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;

/** 提取能力：从路由结果中提取可展示/可消费的结果。 */
@FunctionalInterface
public interface Extractor extends SpaceComponent {

    @Override
    default String code() {
        return getClass().getSimpleName();
    }

    SpaceFragment extract(RouterResult result);
}
