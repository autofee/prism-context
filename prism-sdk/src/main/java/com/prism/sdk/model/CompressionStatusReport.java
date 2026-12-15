package com.prism.sdk.model;

import java.util.Map;

/** 压缩状态快照：供可观测与父层热度聚合。 */
public record CompressionStatusReport(
        String owner,
        CompressionStatus status,
        long plainBytes,
        long compressedBytes,
        long lastAccessNanos,
        long lastTransitionNanos,
        long accessesInWindow,
        int inflightOperations,
        boolean hot,
        Map<String, CompressionStatusReport> children,
        boolean locked,
        SpaceState lockedState,
        String lockedCodecId,
        String lockReason,
        long lockedAtNanos) {

    public CompressionStatusReport(String owner,
                                   CompressionStatus status,
                                   long plainBytes,
                                   long compressedBytes,
                                   long lastAccessNanos,
                                   long lastTransitionNanos,
                                   long accessesInWindow,
                                   int inflightOperations,
                                   boolean hot,
                                   Map<String, CompressionStatusReport> children) {
        this(owner, status, plainBytes, compressedBytes, lastAccessNanos, lastTransitionNanos,
                accessesInWindow, inflightOperations, hot, children, false, null, null, null, 0L);
    }

    public CompressionStatusReport {
        children = children == null ? Map.of() : Map.copyOf(children);
    }

    public CompressionStatusReport withLock(boolean locked, SpaceState lockedState,
                                            String lockedCodecId, String lockReason, long lockedAtNanos) {
        return new CompressionStatusReport(owner, status, plainBytes, compressedBytes,
                lastAccessNanos, lastTransitionNanos, accessesInWindow, inflightOperations,
                hot, children, locked, lockedState, lockedCodecId, lockReason, lockedAtNanos);
    }

    public double ratio() {
        return plainBytes <= 0L ? 0d : (double) compressedBytes / (double) plainBytes;
    }

    /** 本层及子树累计节省字节。 */
    public long savedBytes() {
        long saved = Math.max(0L, plainBytes - compressedBytes);
        for (CompressionStatusReport child : children.values()) {
            saved += child.savedBytes();
        }
        return saved;
    }
}
