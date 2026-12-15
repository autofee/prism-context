package com.prism.sdk.spi;

/** 空间元数据契约；具体实现由 core 或业务方提供。 */
public interface SpaceMeta extends Meta {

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

    default boolean readonly() {
        return false;
    }
}
