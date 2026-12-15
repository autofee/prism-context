package com.prism.sdk.model;

import java.util.Map;

/**
 * 压缩决策上下文。
 *
 * <p>{@code subtreeHot} 与 {@code inflightOperations} 由框架做硬否决，
 * 不参与策略投票，自定义策略无法绕过。</p>
 */
public record CompressionContext(
        CompressionStatus status,
        long plainBytes,
        long compressedBytes,
        long lastAccessNanos,
        long lastTransitionNanos,
        long accessInWindow,
        long nowNanos,
        boolean subtreeHot,
        long subtreeLastAccessNanos,
        int inflightOperations,
        Map<String, CompressionStatusReport> childReports) {

    public CompressionContext {
        childReports = childReports == null ? Map.of() : Map.copyOf(childReports);
    }

    /** 空闲时长（纳秒）；从未访问时视为无穷大。 */
    public long idleNanos() {
        return lastAccessNanos <= 0L
                ? Long.MAX_VALUE
                : Math.max(0L, nowNanos - lastAccessNanos);
    }

    /** 压缩可节省字节数。 */
    public long savingBytes() {
        return plainBytes - compressedBytes;
    }
}
