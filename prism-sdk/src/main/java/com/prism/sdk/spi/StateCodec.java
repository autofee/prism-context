package com.prism.sdk.spi;

import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceState;

import java.util.List;

/**
 * 空间状态编解码 SPI：一种状态表示对应一个实现。
 *
 * <p>实现通过 ServiceLoader 或手动注册进入 StateCodecRegistry；用户可扩展新的状态表示。</p>
 */
public interface StateCodec {

    /** 全局唯一编码 ID，写入块头，决定解码实现。 */
    String id();

    /** 该实现对应的状态。 */
    SpaceState state();

    /** 该实现能否处理这组片段。 */
    default boolean supports(List<SpaceFragment> fragments) {
        return true;
    }

    /** 明文片段 → 状态字节体（不含统一块头）。 */
    byte[] encode(List<SpaceFragment> fragments);

    /** 状态字节体 → 明文片段。 */
    List<SpaceFragment> decode(byte[] body);
}
