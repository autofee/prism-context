package com.prism.core.prism.compress;

import com.prism.sdk.model.CompressionAction;
import com.prism.sdk.model.CompressionContext;
import com.prism.sdk.model.CompressionStatus;
import com.prism.sdk.spi.HeatCompressionPolicy;

/**
 * 默认冷热策略：空闲超过阈值且收益足够时压缩，窗口内访问超阈值时解压。
 * 冷/热阈值分离 + 最短驻留时间构成滞回，避免抖动。
 */
public class DefaultHeatCompressionPolicy implements HeatCompressionPolicy {

    private final String code;
    private final int order;
    private final long idleThresholdNanos;
    private final long hotWindowNanos;
    private final long hotThreshold;
    private final long minResidencyNanos;
    private final long minGainBytes;

    public DefaultHeatCompressionPolicy() {
        this("default-heat", 0, 30_000_000_000L, 10_000_000_000L, 3L, 5_000_000_000L, 64L);
    }

    public DefaultHeatCompressionPolicy(String code, int order, long idleThresholdNanos,
                                        long hotWindowNanos, long hotThreshold,
                                        long minResidencyNanos, long minGainBytes) {
        this.code = code;
        this.order = order;
        this.idleThresholdNanos = idleThresholdNanos;
        this.hotWindowNanos = hotWindowNanos;
        this.hotThreshold = hotThreshold;
        this.minResidencyNanos = minResidencyNanos;
        this.minGainBytes = minGainBytes;
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public int order() {
        return order;
    }

    @Override
    public boolean supports(CompressionStatus status) {
        return status != CompressionStatus.COMPRESSING
                && status != CompressionStatus.DECOMPRESSING;
    }

    @Override
    public CompressionAction decide(CompressionContext ctx) {
        if (!supports(ctx.status())) {
            return CompressionAction.HOLD;
        }
        if (ctx.status() == CompressionStatus.COMPRESSED) {
            long sinceAccess = ctx.lastAccessNanos() <= 0L
                    ? Long.MAX_VALUE
                    : ctx.nowNanos() - ctx.lastAccessNanos();
            if (sinceAccess <= hotWindowNanos && ctx.accessInWindow() >= hotThreshold) {
                return CompressionAction.DECOMPRESS;
            }
        }
        if (ctx.status() == CompressionStatus.PLAIN) {
            long residency = ctx.lastTransitionNanos() <= 0L
                    ? Long.MAX_VALUE
                    : ctx.nowNanos() - ctx.lastTransitionNanos();
            if (ctx.idleNanos() >= idleThresholdNanos
                    && residency >= minResidencyNanos
                    && ctx.savingBytes() >= minGainBytes) {
                return CompressionAction.COMPRESS;
            }
        }
        return CompressionAction.HOLD;
    }
}
