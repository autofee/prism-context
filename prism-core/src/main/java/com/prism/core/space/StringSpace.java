package com.prism.core.space;

import com.prism.core.meta.SequentialMetaBuilder;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.FragmentMeta;
import com.prism.sdk.spi.FragmentMetaBuilder;
import com.prism.sdk.spi.SpaceRouter;

import java.util.List;

/**
 * 连续字符串空间：所有 payload 拼接进一个 StringBuilder，meta 记录 start/length 区间。
 *
 * <p>继承 {@link AbstractSpace}，数据主体为单块 String；适合一次生成、反复按区间读取。</p>
 */
public class StringSpace extends AbstractSpace<StringSpace> {

    public StringSpace(String code) {
        this(code, code);
    }

    public StringSpace(String code, String namespace) {
        super(code, namespace, new SequentialMetaBuilder());
        resetData();
    }

    public StringSpace(String code, String namespace, FragmentMetaBuilder metaBuilder) {
        super(code, namespace, metaBuilder);
        resetData();
    }

    @Override
    protected void resetData() {
        data = new StringBuilder();
    }

    private StringBuilder buffer() {
        return (StringBuilder) data;
    }

    @Override
    public synchronized RouterResult push(SpaceRouter router, SpaceFragment fragment) {
        return super.push(router, fragment);
    }

    @Override
    protected FragmentMeta locate(FragmentMeta base, Object payload) {
        String text = String.valueOf(payload);
        int start = buffer().length();
        buffer().append(text);
        return base.withAttribute("start", start)
                .withAttribute("length", text.length());
    }

    @Override
    protected Object read(FragmentMeta meta) {
        int start = intAttribute(meta, "start");
        int length = intAttribute(meta, "length");
        StringBuilder buffer = buffer();
        if (start < 0 || length < 0 || start + length > buffer.length()) {
            return "";
        }
        return buffer.substring(start, start + length);
    }

    /** 连续存储的内容主体，供 codec 压缩/释放与返回上级棱镜。 */
    public String content() {
        return buffer().toString();
    }

    /** 兼容旧 API：区间索引快照，payload 为 null，身份与 start/length 在 meta 中。 */
    public List<SpaceFragment> index() {
        return metas().stream()
                .map(meta -> SpaceFragment.of(meta, null))
                .toList();
    }

    /** 按 meta 的 start/length 从连续内容中捞回明文片段。 */
    public SpaceFragment slice(SpaceFragment entry) {
        return entry.withPayload(read(entry.meta()));
    }
}
