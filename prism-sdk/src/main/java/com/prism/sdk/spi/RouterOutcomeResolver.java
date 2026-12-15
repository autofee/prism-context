package com.prism.sdk.spi;

import com.prism.sdk.model.RouterOutcome;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;

/** 外部业务判定器：决定一次路由/处理的控制状态。 */
@FunctionalInterface
public interface RouterOutcomeResolver {

    RouterOutcome resolve(SpaceFragment input, RouterResult output);
}
