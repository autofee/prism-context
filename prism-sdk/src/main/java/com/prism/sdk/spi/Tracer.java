package com.prism.sdk.spi;

import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;

/** 轨迹能力：把路由结果转换为轨迹片段。 */
@FunctionalInterface
public interface Tracer extends SpaceComponent {

    @Override
    default String code() {
        return getClass().getSimpleName();
    }

    SpaceFragment trace(RouterResult result);
}
