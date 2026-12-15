package com.prism.sdk.spi;

import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;

/** 轨迹空间：拥有 tracer，可记录路由结果。 */
public interface TraceSpace extends ContextSpace {

    Tracer tracer();

    @Override
    default RouterResult push(SpaceFragment fragment) {
        Object payload = fragment.payload();

        if (payload instanceof RouterResult routerResult) {
            Tracer tracer = tracer();
            if (tracer == null) {
                return RouterResult.none(fragment);
            }

            SpaceFragment traced = tracer.trace(routerResult);
            if (traced == null) {
                return RouterResult.none(fragment);
            }

            return push(SpaceRouter.direct(), traced);
        }

        return RouterResult.none(fragment);
    }
}
