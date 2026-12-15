package com.prism.sdk.spi;

import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;

import java.util.Set;

/** 棱镜编排插槽：不是空间本身，而是持有并编排多个 typed space。 */
public interface ContextPrism {

    String code();

    default String name() {
        return code();
    }

    default Set<String> interests() {
        return Set.of();
    }

    default boolean supports(SpaceFragment fragment) {
        Set<String> interests = interests();
        if (interests.isEmpty()) {
            return true;
        }
        if (interests.contains(fragment.meta().tag())) {
            return true;
        }
        return fragment.meta().attributes().values().stream().anyMatch(interests::contains);
    }

    /** 棱镜顶层数据入口；具体实现决定是否触发 CompressResourceSpace/IndexSpace。 */
    RouterResult append(PrismRouter router, SpaceFragment fragment);

    default RouterResult append(SpaceFragment fragment) {
        return append(PrismRouter.direct(), fragment);
    }

    RouterResult pull(PrismRouter router);

    default RouterResult attachSpace(PrismRouter router, ResourceSpace space) {
        return RouterResult.failed("attach ResourceSpace unsupported");
    }

    default RouterResult attachSpace(PrismRouter router, IndexSpace space) {
        return RouterResult.failed("attach IndexSpace unsupported");
    }

    default RouterResult attachSpace(PrismRouter router, TraceSpace space) {
        return RouterResult.failed("attach TraceSpace unsupported");
    }

    default RouterResult attachSpace(PrismRouter router, ExtractSpace space) {
        return RouterResult.failed("attach ExtractSpace unsupported");
    }
}
