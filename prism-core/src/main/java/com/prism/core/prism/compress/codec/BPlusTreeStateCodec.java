package com.prism.core.prism.compress.codec;

import com.prism.core.prism.compress.state.StateCodecs;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceState;
import com.prism.sdk.spi.FragmentMeta;
import com.prism.sdk.spi.StateCodec;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * B+ 树状态：按 termID 建有序 B+ 树，叶子保存完整的明文片段。
 *
 * <p>状态体自带根节点偏移，可在不解码整棵树的情况下按 key 精确查找。</p>
 */
public class BPlusTreeStateCodec implements StateCodec {

    private static final int MAGIC = 0x42504C52; // BPLR
    private static final byte VERSION = 1;
    private static final int HEADER_SIZE = 21;
    private static final int DEFAULT_ORDER = 32;
    private static final int DEFAULT_MIN_ENTRIES = 8;

    private final int order;

    public BPlusTreeStateCodec() {
        this(DEFAULT_ORDER);
    }

    public BPlusTreeStateCodec(int order) {
        this.order = Math.max(2, order);
    }

    @Override
    public String id() {
        return "bplus-tree";
    }

    @Override
    public SpaceState state() {
        return SpaceState.PACKED;
    }

    @Override
    public boolean supports(List<SpaceFragment> fragments) {
        if (fragments == null || fragments.size() < DEFAULT_MIN_ENTRIES) {
            return false;
        }
        return StateCodecs.numeric(fragments);
    }

    @Override
    public byte[] encode(List<SpaceFragment> fragments) {
        try {
            List<LeafEntry> entries = new ArrayList<>();
            List<SpaceFragment> source = fragments == null ? List.of() : fragments;
            for (SpaceFragment fragment : source) {
                entries.add(new LeafEntry(keyOf(fragment), fragment.meta(), String.valueOf(fragment.payload())));
            }
            entries.sort(Comparator.comparing(LeafEntry::key));

            Built built = build(entries, order);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(HEADER_SIZE + built.totalSize());
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(MAGIC);
            out.writeByte(VERSION);
            out.writeInt(order);
            out.writeInt(built.root().offset);
            out.writeInt(built.nodes().size());
            out.writeInt(entries.size());
            for (Node node : built.nodes()) {
                node.write(out);
            }
            out.flush();
            return bytes.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("bplus tree encode failed", e);
        }
    }

    @Override
    public List<SpaceFragment> decode(byte[] body) {
        try {
            Header header = readHeader(body);
            Map<Integer, Node> nodes = readNodes(body, header);
            List<SpaceFragment> result = new ArrayList<>(Math.max(0, header.entryCount()));
            Deque<Integer> stack = new ArrayDeque<>();
            Set<Integer> visited = new HashSet<>();
            stack.push(header.rootOffset());
            while (!stack.isEmpty()) {
                int offset = stack.pop();
                if (!visited.add(offset)) {
                    continue;
                }
                Node node = nodes.get(offset);
                if (node == null) {
                    throw new IllegalStateException("missing bplus node at offset: " + offset);
                }
                if (node instanceof LeafNode leaf) {
                    for (LeafEntry entry : leaf.entries()) {
                        result.add(SpaceFragment.of(entry.meta(), entry.payload()));
                    }
                } else if (node instanceof InternalNode internal) {
                    for (int i = internal.children().size() - 1; i >= 0; i--) {
                        stack.push(internal.children().get(i));
                    }
                }
            }
            return result;
        } catch (Exception e) {
            throw new IllegalStateException("bplus tree decode failed", e);
        }
    }

    /** 在不还原整棵树的前提下按 key 精确查找。 */
    public SpaceFragment find(byte[] body, String key) {
        try {
            Header header = readHeader(body);
            int offset = header.rootOffset();
            while (true) {
                Node node = readNode(body, offset);
                if (node instanceof LeafNode leaf) {
                    int index = binarySearch(leaf.entries(), key);
                    if (index < 0) {
                        return null;
                    }
                    LeafEntry entry = leaf.entries().get(index);
                    return SpaceFragment.of(entry.meta(), entry.payload());
                }
                if (!(node instanceof InternalNode internal)) {
                    return null;
                }
                int child = 0;
                while (child < internal.separators().size()
                        && key.compareTo(internal.separators().get(child)) >= 0) {
                    child++;
                }
                if (child >= internal.children().size()) {
                    return null;
                }
                offset = internal.children().get(child);
            }
        } catch (Exception e) {
            throw new IllegalStateException("bplus tree find failed", e);
        }
    }

    private static int binarySearch(List<LeafEntry> entries, String key) {
        int low = 0;
        int high = entries.size() - 1;
        while (low <= high) {
            int mid = (low + high) >>> 1;
            int cmp = entries.get(mid).key().compareTo(key);
            if (cmp == 0) {
                return mid;
            }
            if (cmp < 0) {
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return -1;
    }

    private static Built build(List<LeafEntry> entries, int order) {
        List<Node> nodes = new ArrayList<>();
        List<Node> level = new ArrayList<>();
        int cursor = HEADER_SIZE;
        for (int i = 0; i < entries.size(); i += order) {
            List<LeafEntry> chunk = entries.subList(i, Math.min(i + order, entries.size()));
            LeafNode leaf = new LeafNode(new ArrayList<>(chunk));
            leaf.offset = cursor;
            cursor += leaf.size();
            level.add(leaf);
            nodes.add(leaf);
        }
        if (level.isEmpty()) {
            LeafNode leaf = new LeafNode(new ArrayList<>());
            leaf.offset = cursor;
            level.add(leaf);
            nodes.add(leaf);
        }
        for (int i = 0; i < level.size(); i++) {
            LeafNode leaf = (LeafNode) level.get(i);
            leaf.next = i + 1 < level.size() ? level.get(i + 1).offset : -1;
        }
        while (level.size() > 1) {
            List<Node> parents = new ArrayList<>();
            for (int i = 0; i < level.size(); i += order) {
                List<Node> chunk = level.subList(i, Math.min(i + order, level.size()));
                InternalNode parent = new InternalNode(chunk.get(0).firstKey());
                for (int j = 0; j < chunk.size(); j++) {
                    parent.children().add(chunk.get(j).offset);
                    if (j > 0) {
                        parent.separators().add(chunk.get(j).firstKey());
                    }
                }
                parent.offset = cursor;
                cursor += parent.size();
                parents.add(parent);
                nodes.add(parent);
            }
            level = parents;
        }
        return new Built(level.get(0), nodes, cursor - HEADER_SIZE);
    }

    private static Header readHeader(byte[] body) throws java.io.IOException {
        if (body == null || body.length < HEADER_SIZE) {
            throw new IllegalStateException("bplus tree body too short");
        }
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(body));
        if (in.readInt() != MAGIC) {
            throw new IllegalStateException("unknown bplus tree header");
        }
        byte version = in.readByte();
        if (version != VERSION) {
            throw new IllegalStateException("unsupported bplus tree version: " + version);
        }
        int order = in.readInt();
        if (order < 2) {
            throw new IllegalStateException("invalid bplus tree order: " + order);
        }
        int rootOffset = in.readInt();
        int nodeCount = in.readInt();
        int entryCount = in.readInt();
        return new Header(order, rootOffset, nodeCount, entryCount);
    }

    private static Map<Integer, Node> readNodes(byte[] body, Header header) throws java.io.IOException {
        Map<Integer, Node> nodes = new HashMap<>();
        int cursor = HEADER_SIZE;
        for (int i = 0; i < header.nodeCount(); i++) {
            Node node = readNode(body, cursor);
            nodes.put(cursor, node);
            cursor += node.size();
        }
        return nodes;
    }

    private static Node readNode(byte[] body, int offset) throws java.io.IOException {
        if (offset < 0 || offset >= body.length) {
            throw new IllegalStateException("bplus node offset out of range: " + offset);
        }
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(body, offset, body.length - offset));
        byte type = in.readByte();
        if (type == 0) {
            int next = in.readInt();
            int count = Math.max(0, in.readInt());
            List<LeafEntry> entries = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                String key = StateCodecs.readText(in);
                FragmentMeta meta = StateCodecs.readMeta(in);
                String payload = StateCodecs.readText(in);
                entries.add(new LeafEntry(key == null ? "" : key, meta, payload == null ? "" : payload));
            }
            LeafNode leaf = new LeafNode(entries);
            leaf.offset = offset;
            leaf.next = next;
            return leaf;
        }
        if (type == 1) {
            int count = Math.max(0, in.readInt());
            List<Integer> children = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                children.add(in.readInt());
            }
            List<String> separators = new ArrayList<>(Math.max(0, count - 1));
            for (int i = 0; i < count - 1; i++) {
                String separator = StateCodecs.readText(in);
                separators.add(separator == null ? "" : separator);
            }
            InternalNode internal = new InternalNode(separators.isEmpty() ? "" : separators.get(0));
            internal.children().addAll(children);
            internal.separators().addAll(separators);
            internal.offset = offset;
            return internal;
        }
        throw new IllegalStateException("unknown bplus node type: " + type);
    }

    private static String keyOf(SpaceFragment fragment) {
        String key = fragment.meta() == null ? null : fragment.meta().dataId();
        if (key == null || key.isBlank()) {
            return String.valueOf(fragment.payload());
        }
        return key;
    }

    private static int textSize(String value) {
        if (value == null) {
            return 4;
        }
        return 4 + value.getBytes(StandardCharsets.UTF_8).length;
    }

    private static int metaSize(FragmentMeta meta) {
        if (meta == null) {
            return 0;
        }
        ByteArrayOutputStream sink = new ByteArrayOutputStream();
        StateCodecs.writeMeta(new DataOutputStream(sink), meta);
        return sink.size();
    }

    private abstract static class Node {
        int offset;

        abstract int size();

        abstract String firstKey();

        abstract void write(DataOutputStream out) throws Exception;
    }

    private static final class LeafNode extends Node {
        private final List<LeafEntry> entries;
        private int next = -1;

        private LeafNode(List<LeafEntry> entries) {
            this.entries = entries;
        }

        private List<LeafEntry> entries() {
            return entries;
        }

        @Override
        int size() {
            int size = 1 + 4 + 4;
            for (LeafEntry entry : entries) {
                size += textSize(entry.key()) + metaSize(entry.meta()) + textSize(entry.payload());
            }
            return size;
        }

        @Override
        String firstKey() {
            return entries.isEmpty() ? "" : entries.get(0).key();
        }

        @Override
        void write(DataOutputStream out) throws Exception {
            out.writeByte(0);
            out.writeInt(next);
            out.writeInt(entries.size());
            for (LeafEntry entry : entries) {
                StateCodecs.writeText(out, entry.key());
                StateCodecs.writeMeta(out, entry.meta());
                StateCodecs.writeText(out, entry.payload());
            }
        }
    }

    private static final class InternalNode extends Node {
        private final String firstKey;
        private final List<Integer> children = new ArrayList<>();
        private final List<String> separators = new ArrayList<>();

        private InternalNode(String firstKey) {
            this.firstKey = firstKey;
        }

        private List<Integer> children() {
            return children;
        }

        private List<String> separators() {
            return separators;
        }

        @Override
        int size() {
            int size = 1 + 4 + 4 * children.size();
            for (String separator : separators) {
                size += textSize(separator);
            }
            return size;
        }

        @Override
        String firstKey() {
            return firstKey;
        }

        @Override
        void write(DataOutputStream out) throws Exception {
            out.writeByte(1);
            out.writeInt(children.size());
            for (Integer child : children) {
                out.writeInt(child);
            }
            for (String separator : separators) {
                StateCodecs.writeText(out, separator);
            }
        }
    }

    private record LeafEntry(String key, FragmentMeta meta, String payload) {
    }

    private record Header(int order, int rootOffset, int nodeCount, int entryCount) {
    }

    private record Built(Node root, List<Node> nodes, int totalSize) {
    }
}
