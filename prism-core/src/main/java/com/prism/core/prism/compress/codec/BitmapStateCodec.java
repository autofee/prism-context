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
import java.util.BitSet;
import java.util.List;

/** 位图状态：高频词的 docID 列表用 BitSet 表示，解码时还原为升序整数列表。 */
public class BitmapStateCodec implements StateCodec {

    @Override
    public String id() {
        return "bitmap-dense";
    }

    @Override
    public SpaceState state() {
        return SpaceState.BITMAP;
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
                int max = 0;
                for (long value : values) {
                    if (value < 0L) {
                        throw new IllegalArgumentException("bitmap state requires non-negative doc ids");
                    }
                    max = (int) Math.max(max, value);
                }
                BitSet bitmap = new BitSet(max + 1);
                for (long value : values) {
                    bitmap.set((int) value);
                }
                byte[] packed = bitmap.toByteArray();
                out.writeInt(packed.length);
                out.write(packed);
            }
            out.flush();
            return bytes.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("bitmap state encode failed", e);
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
                int length = in.readInt();
                byte[] packed = new byte[Math.max(0, length)];
                in.readFully(packed);
                BitSet bitmap = BitSet.valueOf(packed);
                long[] values = new long[bitmap.cardinality()];
                int index = 0;
                for (int docId = bitmap.nextSetBit(0); docId >= 0; docId = bitmap.nextSetBit(docId + 1)) {
                    values[index++] = docId;
                }
                fragments.add(SpaceFragment.of(meta, StateCodecs.join(values)));
            }
            return fragments;
        } catch (Exception e) {
            throw new IllegalStateException("bitmap state decode failed", e);
        }
    }
}
