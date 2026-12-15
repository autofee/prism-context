package com.prism.sdk.spi;

import com.prism.sdk.model.CompressionAction;
import com.prism.sdk.model.CompressionContext;
import com.prism.sdk.model.CompressionStatus;

/**
 * 冷热压缩策略 SPI。多实现按 {@link #order()} 排序，由 CompressionPolicyRegistry 合并。
 *
 * <p>子树过热与 in-flight 操作由框架硬否决，不经过本接口。</p>
 */
public interface HeatCompressionPolicy {

    String code();

    default int order() {
        return 0;
    }

    default boolean supports(CompressionStatus status) {
        return true;
    }

    CompressionAction decide(CompressionContext ctx);
}
