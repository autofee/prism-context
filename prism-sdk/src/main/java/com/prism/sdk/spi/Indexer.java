package com.prism.sdk.spi;

import com.prism.sdk.model.SpaceFragment;

/** 索引能力：把源片段转换为索引片段。 */
@FunctionalInterface
public interface Indexer extends SpaceComponent {

    @Override
    default String code() {
        return getClass().getSimpleName();
    }

    SpaceFragment reindex(SpaceFragment source);
}
