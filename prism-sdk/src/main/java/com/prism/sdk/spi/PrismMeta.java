package com.prism.sdk.spi;

import java.util.Set;

/** 棱镜元数据契约：一种带兴趣声明的 SpaceMeta。 */
public interface PrismMeta extends SpaceMeta {

    default Set<String> interests() {
        return Set.of();
    }
}
