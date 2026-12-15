package com.prism.core.prism.compress.state;

import com.prism.core.prism.compress.codec.BPlusTreeStateCodec;
import com.prism.core.prism.compress.codec.BitmapStateCodec;
import com.prism.core.prism.compress.codec.BitPackStateCodec;
import com.prism.core.prism.compress.codec.PlainStateCodec;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceState;
import com.prism.sdk.spi.StateCodec;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;

/** 状态 codec 注册表：ServiceLoader 优先，内置实现兜底，按 id 去重。 */
public final class StateCodecRegistry {

    private final Map<String, StateCodec> codecs = new LinkedHashMap<>();

    public StateCodecRegistry() {
        ServiceLoader.load(StateCodec.class).forEach(this::register);
        register(new PlainStateCodec());
        register(new BPlusTreeStateCodec());
        register(new BitPackStateCodec());
        register(new BitmapStateCodec());
    }

    public void register(StateCodec codec) {
        if (codec == null || codec.id() == null || codec.id().isBlank()) {
            return;
        }
        codecs.putIfAbsent(codec.id(), codec);
    }

    public StateCodec codec(String id) {
        return id == null ? null : codecs.get(id);
    }

    /** 返回该状态下第一个可用实现。 */
    public StateCodec forState(SpaceState state) {
        for (StateCodec codec : codecs.values()) {
            if (codec.state() == state) {
                return codec;
            }
        }
        return null;
    }

    /** 返回该状态下第一个能处理当前片段集合的实现；fragments 为空时退化为按状态取第一个。 */
    public StateCodec forState(SpaceState state, List<SpaceFragment> fragments) {
        if (fragments == null) {
            return forState(state);
        }
        for (StateCodec codec : codecs.values()) {
            if (codec.state() == state && codec.supports(fragments)) {
                return codec;
            }
        }
        return null;
    }

    public List<StateCodec> codecs() {
        return List.copyOf(new ArrayList<>(codecs.values()));
    }
}
