package com.prism.sdk.spi;

/** 字节级双向压缩与校验，补齐单向 Compresser 的往返缺口。 */
public interface ByteCodec {

    byte[] compress(byte[] plain);

    byte[] decompress(byte[] packed);

    /** 校验和，用于 evict 前确认压缩副本完整。 */
    long checksum(byte[] bytes);
}
