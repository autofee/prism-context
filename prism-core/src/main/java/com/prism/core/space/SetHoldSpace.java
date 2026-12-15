package com.prism.core.space;

import com.prism.core.meta.SequentialMetaBuilder;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.SpaceRouter;

/** 集合型空间：按 dataId 去重，重复 id 用新片段覆盖。 */
public class SetHoldSpace extends AbstractHoldSpace<SetHoldSpace> {

    public SetHoldSpace(String code) {
        super(code, code, new SequentialMetaBuilder());
    }

    public SetHoldSpace(String code, String namespace) {
        super(code, namespace, new SequentialMetaBuilder());
    }

    @Override
    public RouterResult push(SpaceRouter router, SpaceFragment fragment) {
        if (fragment == null) {
            return RouterResult.none();
        }
        if (isReadOnly()) {
            return RouterResult.failed("read-only space: " + code());
        }
        SpaceFragment built = buildMeta(fragment);
        String id = built.meta().dataId();
        fragments.removeIf(existing -> id != null && id.equals(existing.meta().dataId()));
        fragments.add(built.markProcessed(code()));
        return RouterResult.ok(built.markProcessed(code()));
    }
}
