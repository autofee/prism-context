package com.prism.sdk.model;

/** 空间节点状态：明文 / 整数打包 / 位图 / 跨层卸载。 */
public enum SpaceState {
    PLAIN,
    PACKED,
    BITMAP,
    OFFLOAD
}
