package com.prism.sdk.spi;

import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;

/** 构建空间：拥有 builder，可把源片段构建为结构化片段。 */
public interface BuilderResourceSpace extends ResourceSpace {

    Builder builder();

    @Override
    default RouterResult push(SpaceFragment fragment) {
        Object payload = fragment.payload();

        if (payload instanceof RouterResult routerResult) {
            return push(SpaceRouter.direct(), fragment.withPayload(routerResult));
        }

        Builder builder = builder();
        if (builder == null) {
            return RouterResult.none(fragment);
        }

        SpaceFragment built = builder.build(fragment);
        if (built == null) {
            return RouterResult.none(fragment);
        }

        return push(SpaceRouter.direct(), built);
    }
}
