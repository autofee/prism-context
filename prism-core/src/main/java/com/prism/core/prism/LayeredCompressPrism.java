package com.prism.core.prism;

import com.prism.core.prism.compress.CompressionCompartment;
import com.prism.core.prism.compress.CompressionPolicyRegistry;
import com.prism.core.prism.compress.codec.DefaultStreamCodec;
import com.prism.core.prism.compress.codec.GzipByteCodec;
import com.prism.core.prism.compress.codec.JsonFragmentCodec;
import com.prism.sdk.model.CompressionStatusReport;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceQueryRouter;
import com.prism.sdk.spi.ContextPrism;
import com.prism.sdk.spi.ContextSpace;
import com.prism.sdk.spi.PrismRouter;
import com.prism.sdk.spi.SpaceRouter;
import com.prism.sdk.spi.StreamCodec;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 分层压缩棱镜：自身可产出/还原明文流供父层卸载，同时可主动卸载子棱镜。
 *
 * <p>硬否决：只要目标子棱镜（含其子树）仍热，或有 in-flight 卸载/还原，就不压缩。</p>
 */
public class LayeredCompressPrism extends BasicPrism implements com.prism.sdk.spi.CompressiblePrism {

    private static final String OFFLOAD_TAG = "PRISM_OFFLOAD";

    private final Map<String, ContextPrism> children = new ConcurrentHashMap<>();
    private final Map<String, byte[]> offloaded = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> inflight = new ConcurrentHashMap<>();
    private final CompressionPolicyRegistry policyRegistry;
    private final GzipByteCodec byteCodec;
    private final JsonFragmentCodec fragmentCodec;
    private final StreamCodec streamCodec;
    private final CompressionCompartment compartment;

    public LayeredCompressPrism(String code, ContextSpace defaultSpace) {
        this(code, defaultSpace, Set.of(), new CompressionPolicyRegistry(),
                new GzipByteCodec(), new JsonFragmentCodec(), new DefaultStreamCodec());
    }

    public LayeredCompressPrism(String code, ContextSpace defaultSpace, Set<String> interests,
                                CompressionPolicyRegistry policyRegistry, GzipByteCodec byteCodec,
                                JsonFragmentCodec fragmentCodec, StreamCodec streamCodec) {
        super(code, defaultSpace, interests);
        this.policyRegistry = Objects.requireNonNull(policyRegistry, "policyRegistry");
        this.byteCodec = byteCodec;
        this.fragmentCodec = fragmentCodec;
        this.streamCodec = streamCodec;
        this.compartment = new CompressionCompartment(code, byteCodec, fragmentCodec);
    }

    public LayeredCompressPrism addChild(ContextPrism child) {
        if (child != null && !child.code().equals(code())) {
            children.putIfAbsent(child.code(), child);
        }
        return this;
    }

    public List<ContextPrism> children() {
        return List.copyOf(children.values());
    }

    public boolean isOffloaded(String childCode) {
        return offloaded.containsKey(childCode);
    }

    // ---------- 子层能力：导出 / 还原 / 释放 ----------

    @Override
    public InputStream exportStream(PrismRouter router) {
        final PipedInputStream in = new PipedInputStream(4096);
        final PipedOutputStream out;
        try {
            out = new PipedOutputStream(in);
        } catch (IOException e) {
            throw new UncheckedIOException("export pipe failed", e);
        }
        Thread producer = new Thread(() -> {
            try {
                OutputStream gz = streamCodec.encode(out);
                try {
                    List<SpaceFragment> own = ownFragments();
                    streamCodec.writeFragments(gz, own);
                    for (Map.Entry<String, byte[]> entry : offloaded.entrySet()) {
                        SpaceFragment marker = com.prism.core.model.Fragments.of(
                                code(), entry.getKey(), code(), OFFLOAD_TAG, entry.getValue());
                        streamCodec.writeFragments(gz, List.of(marker));
                    }
                } finally {
                    gz.close();
                }
            } catch (IOException | RuntimeException e) {
                throw new UncheckedIOException("export stream failed", e instanceof IOException io ? io : new IOException(e));
            } finally {
                try {
                    out.close();
                } catch (IOException ignored) {
                    // 消费端提前关闭时忽略
                }
            }
        }, "prism-export-" + code());
        producer.setDaemon(true);
        producer.start();
        return in;
    }

    @Override
    public RouterResult restoreBytes(PrismRouter router, InputStream in) {
        if (isStateLocked()) {
            return RouterResult.failed("space state locked: " + code());
        }
        List<SpaceFragment> restored = new ArrayList<>();
        StreamCodec codec = streamCodec;
        InputStream plain = codec.decode(in);
        codec.readFragments(plain, fragment -> {
            if (OFFLOAD_TAG.equals(fragment.meta().tag())) {
                String childCode = fragment.meta().dataId();
                ContextPrism child = children.get(childCode);
                if (child instanceof com.prism.sdk.spi.CompressiblePrism cp
                        && fragment.payload() instanceof byte[] packed) {
                    offloaded.put(childCode, packed);
                }
            } else {
                restored.add(fragment);
            }
        });
        for (SpaceFragment fragment : restored) {
            defaultSpace().push(SpaceRouter.direct(), fragment);
        }
        compartment.recordAccess();
        return RouterResult.ok(restored);
    }

    @Override
    public RouterResult releaseData(PrismRouter router) {
        if (isStateLocked()) {
            return RouterResult.failed("space state locked: " + code());
        }
        ContextSpace space = defaultSpace();
        if (space instanceof com.prism.core.space.ListHoldSpace list) {
            list.clear();
        } else if (space instanceof com.prism.core.space.DualSpace dual) {
            dual.clear();
        } else {
            return RouterResult.failed("releaseData unsupported for space: " + space.code());
        }
        return RouterResult.ok();
    }

    // ---------- 父层能力：卸载 / 还原子棱镜 ----------

    @Override
    public RouterResult offloadChild(ContextPrism child, PrismRouter router) {
        if (!(child instanceof com.prism.sdk.spi.CompressiblePrism cp)) {
            return RouterResult.failed("child not compressible: " + child.code());
        }
        if (isStateLocked()) {
            return RouterResult.ok().withMetadata("reason", "STATE_LOCKED");
        }
        if (cp.containsLockedState()) {
            return RouterResult.ok()
                    .withMetadata("reason", "STATE_LOCKED")
                    .withMetadata("child", child.code());
        }
        if (offloaded.containsKey(child.code())) {
            return RouterResult.ok().withMetadata("reason", "already offloaded");
        }
        CompressionStatusReport report = cp.status();
        if (isHot(report) || inflight.getOrDefault(child.code(), ZERO).get() > 0) {
            return RouterResult.ok().withMetadata("reason", "HOLD_SUBTREE_HOT");
        }

        AtomicInteger counter = inflight.computeIfAbsent(child.code(), k -> new AtomicInteger());
        counter.incrementAndGet();
        try {
            byte[] packed;
            try (InputStream encoded = cp.exportStream(router)) {
                packed = encoded.readAllBytes();
            } catch (IOException e) {
                throw new UncheckedIOException("offload stream failed", e);
            }
            RouterResult released = cp.releaseData(router);
            if (released.outcome() != com.prism.sdk.model.RouterOutcome.SUCCESS) {
                cp.restoreBytes(router, new ByteArrayInputStream(packed));
                return released.withMetadata("reason", "release failed, rolled back");
            }
            offloaded.put(child.code(), packed);
            return RouterResult.ok().withMetadata("child", child.code())
                    .withMetadata("packedSize", packed.length);
        } finally {
            counter.decrementAndGet();
        }
    }

    @Override
    public RouterResult restoreChild(String childCode, PrismRouter router) {
        byte[] packed = offloaded.get(childCode);
        if (packed == null) {
            return RouterResult.ok().withMetadata("reason", "not offloaded");
        }
        ContextPrism child = children.get(childCode);
        if (!(child instanceof com.prism.sdk.spi.CompressiblePrism cp)) {
            return RouterResult.failed("child not found or not compressible: " + childCode);
        }
        if (cp.containsLockedState()) {
            return RouterResult.failed("space state locked: " + childCode);
        }
        AtomicInteger counter = inflight.computeIfAbsent(childCode, k -> new AtomicInteger());
        counter.incrementAndGet();
        try {
            RouterResult result = cp.restoreBytes(router,
                    new ByteArrayInputStream(packed));
            if (result.outcome() == com.prism.sdk.model.RouterOutcome.SUCCESS) {
                offloaded.remove(childCode);
            }
            return result;
        } finally {
            counter.decrementAndGet();
        }
    }

    // ---------- 状态披露 ----------

    @Override
    public CompressionStatusReport status() {
        Map<String, CompressionStatusReport> childReports = new LinkedHashMap<>();
        for (Map.Entry<String, ContextPrism> entry : children.entrySet()) {
            ContextPrism child = entry.getValue();
            if (child instanceof com.prism.sdk.spi.CompressiblePrism cp) {
                childReports.put(entry.getKey(), cp.status());
            }
        }
        CompressionStatusReport base = compartment.report(childReports, isHot(), totalInflight());
        if (defaultSpace() instanceof com.prism.core.space.DualSpace dual && dual.isLocked()) {
            return base.withLock(true, dual.lockedState(), dual.lockedCodecId(),
                    dual.lockReason(), dual.lockedAtNanos());
        }
        return base;
    }

    /** 本棱镜默认空间是否已锁定状态。 */
    public boolean isStateLocked() {
        return defaultSpace() instanceof com.prism.core.space.DualSpace dual && dual.isLocked();
    }

    @Override
    public boolean containsLockedState() {
        if (isStateLocked()) {
            return true;
        }
        for (ContextPrism child : children.values()) {
            if (child instanceof com.prism.sdk.spi.CompressiblePrism cp && cp.containsLockedState()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isHot() {
        if (compartment.report(Map.of(), false, 0).accessesInWindow() > 0) {
            return true;
        }
        for (ContextPrism child : children.values()) {
            if (child instanceof com.prism.sdk.spi.CompressiblePrism cp && cp.isHot()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public RouterResult append(PrismRouter router, SpaceFragment fragment) {
        return super.append(router, fragment);
    }

    @Override
    public RouterResult pull(PrismRouter router) {
        RouterResult result = super.pull(router);
        compartment.recordAccess();
        return result;
    }

    private List<SpaceFragment> ownFragments() {
        return defaultSpace().pull(SpaceQueryRouter.all()).fragments();
    }

    private int totalInflight() {
        int total = 0;
        for (AtomicInteger value : inflight.values()) {
            total += value.get();
        }
        return total;
    }

    private static boolean isHot(CompressionStatusReport report) {
        if (report.hot()) {
            return true;
        }
        for (CompressionStatusReport child : report.children().values()) {
            if (isHot(child)) {
                return true;
            }
        }
        return false;
    }

    private static final AtomicInteger ZERO = new AtomicInteger(0);
}
