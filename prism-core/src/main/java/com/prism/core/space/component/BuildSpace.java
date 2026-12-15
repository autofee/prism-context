package com.prism.core.space.component;

import com.prism.sdk.spi.Builder;
import com.prism.sdk.spi.BuilderResourceSpace;

/** 构建组件空间：持有 Builder，push 时由 SDK 默认方法构建后写入。 */
public class BuildSpace extends AbstractComponentSpace<BuildSpace> implements BuilderResourceSpace {

    private final Builder builder;

    public BuildSpace(Builder builder) {
        super(builder);
        this.builder = builder;
    }

    public BuildSpace(String code, Builder builder) {
        super(() -> code);
        this.builder = builder;
    }

    @Override
    public Builder builder() {
        return builder;
    }
}
