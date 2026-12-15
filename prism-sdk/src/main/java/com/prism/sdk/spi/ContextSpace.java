package com.prism.sdk.spi;

import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceQueryRouter;

/** 最小上下文空间插槽：按路由推入片段，也可按路由拉出片段。 */
public interface ContextSpace {

    String code();

    default String name() {
        return code();
    }

    default String namespace() {
        return code();
    }

    default int rank() {
        return 0;
    }

    default boolean isReadOnly() {
        return false;
    }

    RouterResult push(SpaceRouter router, SpaceFragment fragment);

    RouterResult pull(SpaceRouter router);

    default RouterResult push(SpaceFragment fragment) {
        return push(SpaceRouter.direct(), fragment);
    }

    default RouterResult pull(String id) {
        return pull(SpaceQueryRouter.byId(id));
    }
}
