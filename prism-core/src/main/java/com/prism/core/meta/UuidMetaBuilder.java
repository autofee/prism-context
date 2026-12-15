package com.prism.core.meta;

import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.SpaceMeta;

import java.util.UUID;

/** UUID 型 dataId：不撞 id、不可重现，适合只追加不回灌的场景。 */
public class UuidMetaBuilder extends AbstractFragmentMetaBuilder {

    public UuidMetaBuilder() {
        this("uuid", 20, "");
    }

    public UuidMetaBuilder(String code, int order, String prefix) {
        super(code, order, prefix);
    }

    @Override
    protected String generateDataId(SpaceFragment fragment, SpaceMeta spaceMeta) {
        return UUID.randomUUID().toString();
    }
}
