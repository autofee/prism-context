package com.prism.core.meta;

import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.SpaceMeta;

import java.util.concurrent.atomic.AtomicLong;

/** 序号型 dataId：每个 builder 实例独立递增，形如 data-1。 */
public class SequentialMetaBuilder extends AbstractFragmentMetaBuilder {

    private final AtomicLong counter = new AtomicLong();

    public SequentialMetaBuilder() {
        this("sequential", 0, "data-");
    }

    public SequentialMetaBuilder(String code, int order, String prefix) {
        super(code, order, prefix);
    }

    @Override
    protected String generateDataId(SpaceFragment fragment, SpaceMeta spaceMeta) {
        return String.valueOf(counter.incrementAndGet());
    }
}
