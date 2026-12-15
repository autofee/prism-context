package com.prism.core.component.indexer;

import com.prism.core.model.Fragments;
import com.prism.core.spi.NumericIndex;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.Indexer;
import com.prism.sdk.spi.SpaceComponent;

/** 数值索引能力：从片段 payload 取数值键写入 NumericIndex。 */
public class NumericIndexer implements Indexer, SpaceComponent {

    @Override
    public String code() {
        return "numeric-indexer";
    }

    private final NumericIndex<String> index;

    public NumericIndexer(NumericIndex<String> index) {
        this.index = index;
    }

    public NumericIndex<String> index() {
        return index;
    }

    @Override
    public SpaceFragment reindex(SpaceFragment source) {
        if (source == null) {
            return null;
        }
        Number key = numberOf(source.payload());
        if (key == null) {
            return null;
        }
        index.put(key, source.id());
        return Fragments.of(source.meta().space(), source.meta().dataId(),
                "numeric-indexer", "INDEX", source.id());
    }

    private static Number numberOf(Object payload) {
        if (payload instanceof Number number) {
            return number;
        }
        if (payload instanceof String text) {
            try {
                return Double.valueOf(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
