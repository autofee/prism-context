package com.prism.core.prism.compress.codec;

import com.prism.sdk.spi.ByteCodec;

import java.util.zip.CRC32;

/** 恒等 ByteCodec：状态编码已由 AdaptiveFragmentCodec 完成，这里只做校验。 */
public class IdentityByteCodec implements ByteCodec {

    @Override
    public byte[] compress(byte[] plain) {
        return plain == null ? new byte[0] : plain.clone();
    }

    @Override
    public byte[] decompress(byte[] packed) {
        return packed == null ? new byte[0] : packed.clone();
    }

    @Override
    public long checksum(byte[] bytes) {
        CRC32 crc = new CRC32();
        if (bytes != null) {
            crc.update(bytes);
        }
        return crc.getValue();
    }
}
