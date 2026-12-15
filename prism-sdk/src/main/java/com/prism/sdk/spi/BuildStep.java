package com.prism.sdk.spi;

import com.prism.sdk.model.SpaceFragment;

/**
 * 可插拔构建步骤：返回 null 表示跳过，由后续步骤或 Builder 接管。
 *
 * <p>语义对齐 core 的 PushStep，但输入/输出对象统一为 SpaceFragment。</p>
 */
@FunctionalInterface
public interface BuildStep {

    SpaceFragment apply(SpaceFragment fragment, SpaceFragment previous);
}
