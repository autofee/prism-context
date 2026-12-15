package com.prism.core.space.component;

import com.prism.sdk.spi.Indexer;

/** 索引组件空间：持有 Indexer，reindex 由 SDK 默认方法处理。 */
public class IndexSpace extends AbstractComponentSpace<IndexSpace>
        implements com.prism.sdk.spi.IndexSpace {

    private final Indexer indexer;

    public IndexSpace(Indexer indexer) {
        super(indexer);
        this.indexer = indexer;
    }

    public IndexSpace(String code, Indexer indexer) {
        super(() -> code);
        this.indexer = indexer;
    }

    @Override
    public Indexer indexer() {
        return indexer;
    }
}
