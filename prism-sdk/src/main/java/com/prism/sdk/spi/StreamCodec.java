package com.prism.sdk.spi;

import com.prism.sdk.model.SpaceFragment;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.function.Consumer;

/**
 * 流式编解码：避免多段 bytes 拼接，支持边读边 push。
 *
 * <p>IO 异常统一包装为 {@link IllegalStateException}，保持上层接口简洁。</p>
 */
public interface StreamCodec {

    /** 把明文写入 sink，返回底层已接压缩的 OutputStream。 */
    OutputStream encode(OutputStream sink);

    /** 读取压缩源，返回明文 InputStream。 */
    InputStream decode(InputStream source);

    void writeFragments(OutputStream out, List<SpaceFragment> fragments);

    /** 边读边交给 sink，由调用方决定 push 到哪个空间，不构造完整列表。 */
    void readFragments(InputStream in, Consumer<SpaceFragment> sink);
}
