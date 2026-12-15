package com.prism.sdk.spi;

import com.prism.sdk.model.SpaceFragment;

/** 压缩能力：把资源片段转换为更适合索引的片段。 */
@FunctionalInterface
public interface Compresser extends SpaceComponent {

    @Override
    default String code() {
        return getClass().getSimpleName();
    }

    SpaceFragment compress(SpaceFragment source);
}
