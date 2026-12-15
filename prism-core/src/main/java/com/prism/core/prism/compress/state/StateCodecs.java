package com.prism.core.prism.compress.state;

import com.prism.core.model.DefaultFragmentMeta;
import com.prism.core.model.DefaultSpaceMeta;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.FragmentMeta;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 状态编解码共用的二进制元信息与整数负载工具。 */
public final class StateCodecs {

    private StateCodecs() {
    }

    public static void writeText(DataOutput out, String value) {
        try {
            if (value == null) {
                out.writeInt(-1);
                return;
            }
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            out.writeInt(bytes.length);
            out.write(bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String readText(DataInput in) {
        try {
            int length = in.readInt();
            if (length < 0) {
                return null;
            }
            byte[] bytes = new byte[length];
            in.readFully(bytes);
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static void writeMeta(DataOutput out, FragmentMeta meta) {
        writeText(out, meta.space().code());
        writeText(out, meta.dataId());
        writeText(out, meta.sourceId());
        writeText(out, meta.tag());
        try {
            out.writeLong(meta.timestamp());
            out.writeInt(meta.ttl());
            out.writeDouble(meta.confidence());
            out.writeBoolean(meta.broadcastable());
            out.writeInt(meta.processedBy().size());
            for (String item : meta.processedBy()) {
                writeText(out, item);
            }
            out.writeInt(meta.attributes().size());
            for (Map.Entry<String, Object> entry : meta.attributes().entrySet()) {
                writeText(out, entry.getKey());
                writeAttributeValue(out, entry.getValue());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static FragmentMeta readMeta(DataInput in) {
        String space = readText(in);
        String dataId = readText(in);
        String sourceId = readText(in);
        String tag = readText(in);
        try {
            long timestamp = in.readLong();
            int ttl = in.readInt();
            double confidence = in.readDouble();
            boolean broadcastable = in.readBoolean();
            int processedCount = in.readInt();
            List<String> processed = new ArrayList<>(processedCount);
            for (int i = 0; i < processedCount; i++) {
                processed.add(readText(in));
            }
            int attributeCount = in.readInt();
            Map<String, Object> attributes = new LinkedHashMap<>();
            for (int i = 0; i < attributeCount; i++) {
                String key = readText(in);
                attributes.put(key, readAttributeValue(in));
            }
            return new DefaultFragmentMeta(DefaultSpaceMeta.of(space == null ? "" : space),
                    dataId, sourceId, tag, timestamp, ttl, confidence, broadcastable,
                    processed, attributes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void writeAttributeValue(DataOutput out, Object value) {
        try {
            if (value == null) {
                out.writeByte(0);
            } else if (value instanceof Number number) {
                out.writeByte(1);
                out.writeDouble(number.doubleValue());
            } else if (value instanceof Boolean bool) {
                out.writeByte(2);
                out.writeBoolean(bool);
            } else {
                out.writeByte(3);
                writeText(out, String.valueOf(value));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Object readAttributeValue(DataInput in) {
        try {
            int kind = in.readByte();
            return switch (kind) {
                case 1 -> in.readDouble();
                case 2 -> in.readBoolean();
                case 3 -> readText(in);
                default -> null;
            };
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** 从 payload 里解析整数列表；非纯整数返回空数组。 */
    public static long[] numbers(String payload) {
        if (payload == null || payload.isBlank()) {
            return new long[0];
        }
        String[] parts = payload.trim().split("[,\\s;]+");
        long[] values = new long[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                values[i] = Long.parseLong(parts[i]);
            } catch (NumberFormatException e) {
                return new long[0];
            }
        }
        return values;
    }

    public static boolean numeric(List<SpaceFragment> fragments) {
        if (fragments == null || fragments.isEmpty()) {
            return false;
        }
        for (SpaceFragment fragment : fragments) {
            if (numbers(String.valueOf(fragment.payload())).length == 0) {
                return false;
            }
        }
        return true;
    }

    public static String join(long[] values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(values[i]);
        }
        return sb.toString();
    }

    public static void writeVarLong(DataOutput out, long value) {
        try {
            long v = value;
            while ((v & ~0x7FL) != 0L) {
                out.writeByte((int) (v & 0x7FL) | 0x80);
                v >>>= 7;
            }
            out.writeByte((int) v);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static long readVarLong(DataInput in) {
        try {
            long result = 0L;
            int shift = 0;
            while (true) {
                int b = in.readUnsignedByte();
                result |= (long) (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    return result;
                }
                shift += 7;
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
