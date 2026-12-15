package com.prism.core.prism.compress.codec;

import com.prism.sdk.spi.ByteCodec;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.CRC32;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** GZIP 字节编解码：对齐现有 ZipCompresser 的压缩语义，补齐解压与校验。 */
public class GzipByteCodec implements ByteCodec {

    @Override
    public byte[] compress(byte[] plain) {
        if (plain == null) {
            return new byte[0];
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             GZIPOutputStream gzip = new GZIPOutputStream(out)) {
            gzip.write(plain);
            gzip.finish();
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("gzip compress failed", e);
        }
    }

    @Override
    public byte[] decompress(byte[] packed) {
        if (packed == null || packed.length == 0) {
            return new byte[0];
        }
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(packed));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            in.transferTo(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("gzip decompress failed", e);
        }
    }

    @Override
    public long checksum(byte[] bytes) {
        CRC32 crc = new CRC32();
        if (bytes != null) {
            crc.update(bytes);
        }
        return crc.getValue();
    }

    /** 包装为流式压缩输出，close 时完成 GZIP 收尾。 */
    public OutputStream encoding(OutputStream sink) {
        try {
            return new GZIPOutputStream(sink);
        } catch (IOException e) {
            throw new IllegalStateException("gzip stream init failed", e);
        }
    }

    /** 包装为流式解压输入。 */
    public InputStream decoding(InputStream source) {
        try {
            return new GZIPInputStream(source);
        } catch (IOException e) {
            throw new IllegalStateException("gzip stream init failed", e);
        }
    }
}
