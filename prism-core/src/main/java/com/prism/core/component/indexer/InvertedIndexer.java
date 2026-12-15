package com.prism.core.component.indexer;

import com.prism.core.model.Fragments;
import com.prism.core.spi.InvertedIndex;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.Indexer;
import com.prism.sdk.spi.SpaceComponent;

/** 倒排索引能力：以片段 id 为文档、payload 文本为内容建立索引。 */
public class InvertedIndexer implements Indexer, SpaceComponent {

    @Override
    public String code() {
        return "inverted-indexer";
    }

    private final InvertedIndex index;

    public InvertedIndexer(InvertedIndex index) {
        this.index = index;
    }

    public InvertedIndex index() {
        return index;
    }

    @Override
    public SpaceFragment reindex(SpaceFragment source) {
        if (source == null) {
            return null;
        }
        index.put(source.id(), String.valueOf(source.payload()));
        return Fragments.of(source.meta().space(), source.meta().dataId(),
                "inverted-indexer", "INDEX", source.id());
    }
}
