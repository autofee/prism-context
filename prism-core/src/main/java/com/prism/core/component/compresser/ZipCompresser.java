package com.prism.core.component.compresser;

import com.prism.core.model.Fragments;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.Compresser;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPOutputStream;

/** 明文流 → zip 字节流，输出 payload 为 byte[]。 */
public class ZipCompresser implements Compresser {

    @Override
    public String code() {
        return "zip";
    }

    @Override
    public SpaceFragment compress(SpaceFragment source) {
        if (source == null) {
            return null;
        }
        byte[] text = String.valueOf(source.payload()).getBytes(StandardCharsets.UTF_8);
        byte[] zipped = zip(text);
        return Fragments.of(source.meta().space(), source.meta().dataId(),
                "zip", "ZIP", zipped);
    }

    private static byte[] zip(byte[] raw) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             GZIPOutputStream gzip = new GZIPOutputStream(out)) {
            gzip.write(raw);
            gzip.finish();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("zip failed", e);
        }
    }
}
