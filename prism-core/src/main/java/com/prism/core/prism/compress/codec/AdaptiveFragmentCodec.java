package com.prism.core.prism.compress.codec;

import com.prism.core.prism.compress.state.MetaStateResolver;
import com.prism.core.prism.compress.state.StateCodecRegistry;
import com.prism.core.prism.compress.state.StateCodecs;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceState;
import com.prism.sdk.spi.FragmentCodec;
import com.prism.sdk.spi.StateCodec;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.List;

/**
 * 自适应片段编码：按 meta 选状态，写入状态头，解码时按头分派到对应 codec。
 *
 * <p>ContextStorage 仍只看到明文片段；状态字节只在 Space/Prism 内部流动。</p>
 */
public class AdaptiveFragmentCodec implements FragmentCodec {

    private static final int MAGIC = 0x50535354; // PSST

    private final StateCodecRegistry registry;
    private final MetaStateResolver resolver;

    public AdaptiveFragmentCodec() {
        this(new StateCodecRegistry(), new MetaStateResolver());
    }

    public AdaptiveFragmentCodec(StateCodecRegistry registry, MetaStateResolver resolver) {
        this.registry = registry == null ? new StateCodecRegistry() : registry;
        this.resolver = resolver == null ? new MetaStateResolver() : resolver;
    }

    /** 返回当前片段集合将被选中的状态 codec id，供状态锁定与观测使用。 */
    public String codecIdFor(List<SpaceFragment> fragments) {
        try {
            SpaceState state = resolver.resolve(fragments, false);
            StateCodec codec = registry.forState(state, fragments);
            if (codec == null || codec.state() == SpaceState.OFFLOAD) {
                codec = registry.forState(SpaceState.PLAIN, fragments);
            }
            return codec == null ? null : codec.id();
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public byte[] encode(List<SpaceFragment> fragments) {
        try {
            SpaceState state = resolver.resolve(fragments, false);
            StateCodec codec = registry.forState(state, fragments);
            if (codec == null || codec.state() == SpaceState.OFFLOAD) {
                codec = registry.forState(SpaceState.PLAIN, fragments);
                state = SpaceState.PLAIN;
            }
            byte[] body = codec.encode(fragments);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(body.length + 32);
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(MAGIC);
            out.writeByte(state.ordinal());
            StateCodecs.writeText(out, codec.id());
            out.writeInt(body.length);
            out.write(body);
            out.flush();
            return bytes.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("adaptive state encode failed", e);
        }
    }

    @Override
    public List<SpaceFragment> decode(byte[] bytes) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes == null ? new byte[0] : bytes));
            if (in.readInt() != MAGIC) {
                throw new IllegalStateException("unknown adaptive state header");
            }
            in.readByte();
            String codecId = StateCodecs.readText(in);
            int length = in.readInt();
            byte[] body = new byte[Math.max(0, length)];
            in.readFully(body);
            StateCodec codec = registry.codec(codecId);
            if (codec == null) {
                throw new IllegalStateException("unknown state codec: " + codecId);
            }
            return codec.decode(body);
        } catch (Exception e) {
            throw new IllegalStateException("adaptive state decode failed", e);
        }
    }
}
