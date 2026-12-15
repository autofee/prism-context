package com.prism.sdk.spi;

import com.prism.sdk.model.CompressionStatusReport;
import com.prism.sdk.model.RouterResult;

import java.io.InputStream;

/**
 * 可分层压缩的棱镜：既作为子层被父层卸载/还原，也能主动卸载自己的子棱镜。
 */
public interface CompressiblePrism extends ContextPrism {

    /** 子层产出明文流，父层消费并负责 close。 */
    InputStream exportStream(PrismRouter router);

    /** 父层产出明文流，子层还原并负责 close。 */
    RouterResult restoreBytes(PrismRouter router, InputStream in);

    /** 释放子层内存数据。 */
    RouterResult releaseData(PrismRouter router);

    /** 父层：导出子棱镜数据、压缩、再让子层释放。 */
    RouterResult offloadChild(ContextPrism child, PrismRouter router);

    /** 父层：还原已卸载的子棱镜。 */
    RouterResult restoreChild(String childCode, PrismRouter router);

    CompressionStatusReport status();

    /** 热点判定，供父层递归聚合。 */
    boolean isHot();

    /** 子树中是否存在被锁定状态的 space；存在时禁止跨层 offload。 */
    default boolean containsLockedState() {
        return false;
    }
}
