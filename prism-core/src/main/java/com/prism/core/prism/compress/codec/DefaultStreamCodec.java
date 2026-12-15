package com.prism.core.prism.compress.codec;

import com.prism.core.prism.compress.FragmentJson;
import com.prism.core.util.JsonCodec;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.StreamCodec;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;

/** 行式 JSON 流式编解码：每行一个片段，边写边压、边读边 push，无 bytes 拼接。 */
public class DefaultStreamCodec implements StreamCodec {

    private final GzipByteCodec gzip;

    public DefaultStreamCodec() {
        this(new GzipByteCodec());
    }

    public DefaultStreamCodec(GzipByteCodec gzip) {
        this.gzip = gzip;
    }

    @Override
    public OutputStream encode(OutputStream sink) {
        return gzip.encoding(sink);
    }

    @Override
    public InputStream decode(InputStream source) {
        return gzip.decoding(source);
    }

    @Override
    public void writeFragments(OutputStream out, List<SpaceFragment> fragments) {
        try {
            BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(out, StandardCharsets.UTF_8));
            if (fragments != null) {
                for (SpaceFragment fragment : fragments) {
                    writer.write(JsonCodec.write(FragmentJson.toMap(fragment)));
                    writer.newLine();
                }
            }
            writer.flush();
        } catch (IOException e) {
            throw new UncheckedIOException("write fragments failed", e);
        }
    }

    @Override
    public void readFragments(InputStream in, Consumer<SpaceFragment> sink) {
        try {
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                Object parsed = JsonCodec.read(line);
                sink.accept(FragmentJson.fromMap(parsed));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("read fragments failed", e);
        }
    }
}
