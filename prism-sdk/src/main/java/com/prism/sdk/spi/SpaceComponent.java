package com.prism.sdk.spi;

/**
 * 空间组件标记契约：只有 code 与 name，用于动态挂载/卸载时标识组件身份。
 */
public interface SpaceComponent extends Meta {

    String code();

    default String name() {
        return code();
    }
}
