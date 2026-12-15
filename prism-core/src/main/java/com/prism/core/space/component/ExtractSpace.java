package com.prism.core.space.component;

import com.prism.sdk.spi.Extractor;

/** 提取组件空间：持有 Extractor，仅消费 RouterResult 载荷。 */
public class ExtractSpace extends AbstractComponentSpace<ExtractSpace>
        implements com.prism.sdk.spi.ExtractSpace {

    private final Extractor extractor;

    public ExtractSpace(Extractor extractor) {
        super(extractor);
        this.extractor = extractor;
    }

    public ExtractSpace(String code, Extractor extractor) {
        super(() -> code);
        this.extractor = extractor;
    }

    @Override
    public Extractor extractor() {
        return extractor;
    }
}
