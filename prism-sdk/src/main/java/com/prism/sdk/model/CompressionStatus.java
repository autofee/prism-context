package com.prism.sdk.model;

/** 压缩驻留状态：明文 / 压缩 / 过渡态 / 空。 */
public enum CompressionStatus {
    EMPTY,
    PLAIN,
    COMPRESSED,
    COMPRESSING,
    DECOMPRESSING
}
