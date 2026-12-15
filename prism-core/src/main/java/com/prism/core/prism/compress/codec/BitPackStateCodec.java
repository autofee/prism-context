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
import java.util.Arrays;
import java.util.List;

/** 整数打包状态：docID 排序后 delta + varint 编码。 */
public class BitPackStateCodec implements StateCodec {

    @Override
    public String id() {
        return "bitpack-delta";
    }

    @Override
    public SpaceState state() {
        return SpaceState.PACKED;
    }

    @Override
    public boolean supports(List<SpaceFragment> fragments) {
        return StateCodecs.numeric(fragments);
    }

    @Override
    public byte[] encode(List<SpaceFragment> fragments) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(fragments.size());
            for (SpaceFragment fragment : fragments) {
                StateCodecs.writeMeta(out, fragment.meta());
                long[] values = StateCodecs.numbers(String.valueOf(fragment.payload()));
                Arrays.sort(values);
                StateCodecs.writeVarLong(out, values.length);
                long previous = 0L;
                for (long value : values) {
                    StateCodecs.writeVarLong(out, value - previous);
                    previous = value;
                }
            }
            out.flush();
            return bytes.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("bitpack state encode failed", e);
        }
    }

    @Override
    public List<SpaceFragment> decode(byte[] body) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(body == null ? new byte[0] : body));
            int count = in.readInt();
            List<SpaceFragment> fragments = new ArrayList<>(Math.max(0, count));
            for (int i = 0; i < count; i++) {
                var meta = StateCodecs.readMeta(in);
                int size = (int) StateCodecs.readVarLong(in);
                long[] values = new long[Math.max(0, size)];
                long current = 0L;
                for (int j = 0; j < values.length; j++) {
                    current += StateCodecs.readVarLong(in);
                    values[j] = current;
                }
                fragments.add(SpaceFragment.of(meta, StateCodecs.join(values)));
            }
            return fragments;
        } catch (Exception e) {
            throw new IllegalStateException("bitpack state decode failed", e);
        }
    }
}
