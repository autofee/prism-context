package com.prism.sdk.spi;

/** 最小上下文存储插槽。 */
public interface ContextStore {

    String code();

    default String name() {
        return code();
    }

    void load(ContextSpace space);

    void flush(ContextSpace space);
}
