package com.prism.core.space.component;

import com.prism.sdk.spi.Compresser;
import com.prism.sdk.spi.CompressResourceSpace;

/** 压缩组件空间：持有 Compresser，push 时由 SDK 默认方法压缩后写入。 */
public class CompressSpace extends AbstractComponentSpace<CompressSpace> implements CompressResourceSpace {

    private final Compresser compresser;

    public CompressSpace(Compresser compresser) {
        super(compresser);
        this.compresser = compresser;
    }

    public CompressSpace(String code, Compresser compresser) {
        super(() -> code);
        this.compresser = compresser;
    }

    @Override
    public Compresser compresser() {
        return compresser;
    }
}
