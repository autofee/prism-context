package com.prism.sdk.spi;

import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceQueryRouter;

/** 提取空间：收到 RouterResult 载荷时调用 extractor，并把提取结果写回空间。 */
public interface ExtractSpace extends ContextSpace {

    Extractor extractor();

    @Override
    default RouterResult push(SpaceFragment fragment) {
        Object payload = fragment.payload();

        if (payload instanceof RouterResult routerResult) {
            Extractor extractor = extractor();
            if (extractor == null) {
                return RouterResult.none(fragment);
            }

            SpaceFragment extracted = extractor.extract(routerResult);
            if (extracted == null) {
                return RouterResult.none(fragment);
            }

            return push(SpaceRouter.direct(), extracted);
        }

        return RouterResult.none(fragment);
    }

    default RouterResult pull(String id) {
        return pull(SpaceQueryRouter.byId(id));
    }
}
