package com.prism.core.space.component;

import com.prism.core.space.AbstractHoldSpace;
import com.prism.sdk.spi.TraceSpace;
import com.prism.sdk.spi.Tracer;

/** 轨迹空间：持有 Tracer，仅消费 RouterResult 载荷。 */
public class TraceSpaceImpl extends AbstractHoldSpace<TraceSpaceImpl> implements TraceSpace {

    private final Tracer tracer;

    public TraceSpaceImpl(String code, Tracer tracer) {
        super(code);
        this.tracer = tracer;
    }

    @Override
    public Tracer tracer() {
        return tracer;
    }
}
