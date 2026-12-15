package com.prism.core.prism.compress.codec;

import com.prism.core.prism.compress.state.StateCodecs;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceState;
import com.prism.sdk.spi.StateCodec;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.List;

/** 明文二进制状态：无压缩，仅做二进制 framing，替代 JSON 行式序列化。 */
public class PlainStateCodec implements StateCodec {

    @Override
    public String id() {
        return "plain-binary";
    }

    @Override
    public SpaceState state() {
        return SpaceState.PLAIN;
    }

    @Override
    public byte[] encode(List<SpaceFragment> fragments) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            List<SpaceFragment> source = fragments == null ? List.of() : fragments;
            out.writeInt(source.size());
            for (SpaceFragment fragment : source) {
                StateCodecs.writeMeta(out, fragment.meta());
                StateCodecs.writeText(out, String.valueOf(fragment.payload()));
            }
            out.flush();
            return bytes.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("plain state encode failed", e);
        }
    }

    @Override
    public List<SpaceFragment> decode(byte[] body) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(body == null ? new byte[0] : body));
            int count = in.readInt();
            List<SpaceFragment> fragments = new ArrayList<>(Math.max(0, count));
            for (int i = 0; i < count; i++) {
                fragments.add(SpaceFragment.of(StateCodecs.readMeta(in), StateCodecs.readText(in)));
            }
            return fragments;
        } catch (Exception e) {
            throw new IllegalStateException("plain state decode failed", e);
        }
    }
}
