package com.prism.core.prism.compress;

import com.prism.sdk.model.CompressionAction;
import com.prism.sdk.model.CompressionContext;
import com.prism.sdk.model.CompressionStatus;
import com.prism.sdk.model.CompressionStatusReport;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.ByteCodec;
import com.prism.sdk.spi.FragmentCodec;

import java.util.Map;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.LongSupplier;

/**
 * 单个 owner 的双表示状态机：持有明文字节或压缩字节，管理状态与热度，执行压缩/解压原子切换。
 *
 * <p>所有公开的 residency 变更都在写锁内完成过渡态，读要么看到完整明文，要么看到完整压缩块。</p>
 */
public class CompressionCompartment {

    private final String owner;
    private final ByteCodec byteCodec;
    private final FragmentCodec fragmentCodec;
    private final LongSupplier clock;

    private final Object lock = new Object();

    private volatile CompressionStatus status = CompressionStatus.EMPTY;
    private volatile byte[] plain;
    private volatile byte[] packed;
    private volatile long checksum;
    private volatile long lastAccessNanos;
    private volatile long lastTransitionNanos;
    private long accessWindowStart;
    private long accessesInWindow;

    public CompressionCompartment(String owner, ByteCodec byteCodec, FragmentCodec fragmentCodec) {
        this(owner, byteCodec, fragmentCodec, System::nanoTime);
    }

    public CompressionCompartment(String owner, ByteCodec byteCodec, FragmentCodec fragmentCodec,
                                  LongSupplier clock) {
        this.owner = owner;
        this.byteCodec = byteCodec;
        this.fragmentCodec = fragmentCodec;
        this.clock = clock;
        this.accessWindowStart = clock.getAsLong();
    }

    public String owner() {
        return owner;
    }

    public CompressionStatus status() {
        return status;
    }

    /** 记录一次访问（push / pull / 子层还原），用于热度判定。 */
    public void recordAccess() {
        synchronized (lock) {
            long now = clock.getAsLong();
            long window = now - accessWindowStart;
            if (window > 10_000_000_000L) {
                accessWindowStart = now;
                accessesInWindow = 0;
            }
            accessesInWindow++;
            lastAccessNanos = now;
        }
    }

    /** 用明文片段刷新明文快照；会先把状态置回 PLAIN。 */
    public void refreshPlain(java.util.List<SpaceFragment> fragments) {
        byte[] bytes = fragmentCodec.encode(fragments);
        synchronized (lock) {
            if (status == CompressionStatus.COMPRESSING || status == CompressionStatus.DECOMPRESSING) {
                throw new IllegalStateException("concurrent transition on " + owner);
            }
            plain = bytes;
            packed = null;
            checksum = 0L;
            status = bytes.length == 0 ? CompressionStatus.EMPTY : CompressionStatus.PLAIN;
            lastTransitionNanos = clock.getAsLong();
        }
    }

    /** 空闲压缩：明文 → 压缩，返回压缩字节；明文在调用方确认后由 clearPlain 释放。 */
    public byte[] compress() {
        synchronized (lock) {
            if (status != CompressionStatus.PLAIN || plain == null) {
                return packed;
            }
            status = CompressionStatus.COMPRESSING;
        }
        byte[] source = plain;
        byte[] result = byteCodec.compress(source);
        long sum = byteCodec.checksum(result);
        synchronized (lock) {
            packed = result;
            checksum = sum;
            status = CompressionStatus.COMPRESSED;
            lastTransitionNanos = clock.getAsLong();
        }
        return result;
    }

    /** 解压：压缩字节 → 明文，返回解码后的片段；调用方 push 回空间后 clearPacked。 */
    public java.util.List<SpaceFragment> decompress() {
        byte[] source;
        long expected;
        synchronized (lock) {
            if (status != CompressionStatus.COMPRESSED || packed == null) {
                return fragmentCodec.decode(plain == null ? new byte[0] : plain);
            }
            status = CompressionStatus.DECOMPRESSING;
            source = packed;
            expected = checksum;
        }
        byte[] raw = byteCodec.decompress(source);
        if (byteCodec.checksum(source) != expected) {
            synchronized (lock) {
                status = CompressionStatus.COMPRESSED;
            }
            throw new IllegalStateException("checksum mismatch on decompress: " + owner);
        }
        java.util.List<SpaceFragment> fragments = fragmentCodec.decode(raw);
        synchronized (lock) {
            plain = raw;
            status = CompressionStatus.PLAIN;
            lastTransitionNanos = clock.getAsLong();
        }
        return fragments;
    }

    /** 压缩成功后释放明文内存。 */
    public void clearPlain() {
        synchronized (lock) {
            plain = null;
        }
    }

    /** 解压成功后释放压缩内存。 */
    public void clearPacked() {
        synchronized (lock) {
            packed = null;
            checksum = 0L;
        }
    }

    /** 安装外部传入的压缩块（父层卸载子层时由父层持有字节）。 */
    public void installPacked(byte[] bytes) {
        synchronized (lock) {
            plain = null;
            packed = bytes;
            checksum = byteCodec.checksum(bytes);
            status = bytes == null || bytes.length == 0
                    ? CompressionStatus.EMPTY
                    : CompressionStatus.COMPRESSED;
            lastTransitionNanos = clock.getAsLong();
        }
    }

    public byte[] packedBytes() {
        byte[] bytes = packed;
        return bytes == null ? new byte[0] : bytes.clone();
    }

    public CompressionContext context(boolean subtreeHot, int inflight,
                                      Map<String, CompressionStatusReport> childReports) {
        synchronized (lock) {
            long now = clock.getAsLong();
            return new CompressionContext(
                    status,
                    plain == null ? 0L : plain.length,
                    packed == null ? 0L : packed.length,
                    lastAccessNanos,
                    lastTransitionNanos,
                    accessesInWindow,
                    now,
                    subtreeHot,
                    lastAccessNanos,
                    inflight,
                    childReports);
        }
    }

    public CompressionStatusReport report(Map<String, CompressionStatusReport> children,
                                          boolean hot, int inflight) {
        synchronized (lock) {
            return new CompressionStatusReport(
                    owner, status,
                    plain == null ? 0L : plain.length,
                    packed == null ? 0L : packed.length,
                    lastAccessNanos,
                    lastTransitionNanos,
                    accessesInWindow,
                    inflight,
                    hot,
                    children);
        }
    }

    /** 供策略判断是否需要动作；硬否决在调用方执行。 */
    public CompressionAction actionOf(CompressionAction action) {
        return action;
    }
}
