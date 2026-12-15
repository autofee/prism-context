package com.prism.core.space;

import com.prism.core.prism.compress.CompressionCompartment;
import com.prism.core.meta.FragmentMetaBuilderRegistry;
import com.prism.core.prism.compress.CompressionPolicyRegistry;
import com.prism.core.prism.compress.codec.AdaptiveFragmentCodec;
import com.prism.core.prism.compress.codec.GzipByteCodec;
import com.prism.core.prism.compress.codec.JsonFragmentCodec;
import com.prism.core.model.DefaultSpaceMeta;
import com.prism.sdk.model.CompressionAction;
import com.prism.sdk.model.CompressionStatus;
import com.prism.sdk.model.CompressionStatusReport;
import com.prism.sdk.model.RouterOutcome;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceQueryRouter;
import com.prism.sdk.model.SpaceState;
import com.prism.sdk.spi.SpaceMeta;
import com.prism.sdk.spi.ByteCodec;
import com.prism.sdk.spi.ContextSpace;
import com.prism.sdk.spi.FragmentCodec;
import com.prism.sdk.spi.FragmentMetaBuilder;
import com.prism.sdk.spi.SpaceRouter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 复合末端空间：spaceA 持有明文片段，spaceB 持有压缩字节。
 *
 * <p>空闲由策略触发 compress（明文压缩后释放 spaceA），热访问触发 decompress
 * （还原明文后释放 spaceB）。查询永远拿到明文视图——冷读取走 preview，不改变驻留状态。</p>
 */
public class DualSpace implements ContextSpace {

    private final String code;
    private final String namespace;
    private final SpaceMeta meta;
    private final ListHoldSpace spaceA;
    private final ListHoldSpace spaceB;
    private final CompressionCompartment compartment;
    private final CompressionPolicyRegistry policyRegistry;
    private final ByteCodec byteCodec;
    private final FragmentCodec fragmentCodec;
    private final FragmentMetaBuilder metaBuilder;
    private final long hotWindowNanos;
    private final long hotThreshold;

    private volatile boolean locked;
    private volatile SpaceState lockedState;
    private volatile String lockedCodecId;
    private volatile String lockReason;
    private volatile long lockedAtNanos;

    public DualSpace(String code) {
        this(code, code, new CompressionPolicyRegistry(), new GzipByteCodec(), new JsonFragmentCodec(),
                10_000_000_000L, 3L);
    }

    public DualSpace(String code, CompressionPolicyRegistry policyRegistry,
                     ByteCodec byteCodec, FragmentCodec fragmentCodec) {
        this(code, code, policyRegistry, byteCodec, fragmentCodec,
                10_000_000_000L, 3L);
    }

    public DualSpace(String code, String namespace, CompressionPolicyRegistry policyRegistry,
                     ByteCodec byteCodec, FragmentCodec fragmentCodec,
                     long hotWindowNanos, long hotThreshold) {
        this(code, namespace, policyRegistry, byteCodec, fragmentCodec,
                new FragmentMetaBuilderRegistry().first(), hotWindowNanos, hotThreshold);
    }

    public DualSpace(String code, String namespace, CompressionPolicyRegistry policyRegistry,
                     ByteCodec byteCodec, FragmentCodec fragmentCodec, FragmentMetaBuilder metaBuilder,
                     long hotWindowNanos, long hotThreshold) {
        this.code = Objects.requireNonNull(code, "code");
        this.namespace = namespace == null || namespace.isBlank() ? code : namespace;
        this.meta = DefaultSpaceMeta.of(code);
        this.spaceA = new ListHoldSpace(code + "-A", namespace);
        this.spaceB = new ListHoldSpace(code + "-B", namespace);
        this.byteCodec = byteCodec;
        this.fragmentCodec = fragmentCodec;
        this.metaBuilder = metaBuilder;
        this.policyRegistry = policyRegistry;
        this.hotWindowNanos = hotWindowNanos;
        this.hotThreshold = hotThreshold;
        this.compartment = new CompressionCompartment(code, byteCodec, fragmentCodec);
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public String namespace() {
        return namespace;
    }

    public ListHoldSpace plainSpace() {
        return spaceA;
    }

    public ListHoldSpace packedSpace() {
        return spaceB;
    }

    public CompressionStatusReport status() {
        CompressionStatusReport base = compartment.report(Map.of(), isHot(), 0);
        return base.withLock(locked, lockedState, lockedCodecId, lockReason, lockedAtNanos);
    }

    public boolean isLocked() {
        return locked;
    }

    public SpaceState lockedState() {
        return lockedState;
    }

    public String lockedCodecId() {
        return lockedCodecId;
    }

    public String lockReason() {
        return lockReason;
    }

    public long lockedAtNanos() {
        return lockedAtNanos;
    }

    /** 锁死当前表示状态；空/未压缩空间锁定为 PLAIN，压缩态锁定为 PACKED。 */
    public synchronized RouterResult lockCurrent() {
        return lockCurrent(null);
    }

    public synchronized RouterResult lockCurrent(String reason) {
        if (locked) {
            return RouterResult.ok()
                    .withMetadata("reason", "ALREADY_LOCKED")
                    .withMetadata("lockedState", lockedState);
        }
        if (isTransitioning()) {
            return RouterResult.failed("space state transitioning: " + code);
        }
        SpaceState state = isCompressed() ? SpaceState.PACKED : SpaceState.PLAIN;
        locked = true;
        lockedState = state;
        lockedCodecId = currentCodecId();
        lockReason = reason;
        lockedAtNanos = System.nanoTime();
        return RouterResult.ok().withMetadata("lockedState", state);
    }

    /** 先压缩到 PACKED，再冻结为锁定状态。 */
    public synchronized RouterResult lockCompressed() {
        return lockCompressed(null);
    }

    public synchronized RouterResult lockCompressed(String reason) {
        if (locked) {
            if (lockedState == SpaceState.PACKED) {
                return RouterResult.ok()
                        .withMetadata("reason", "ALREADY_LOCKED")
                        .withMetadata("lockedState", lockedState);
            }
            return lockedFailure();
        }
        if (isTransitioning()) {
            return RouterResult.failed("space state transitioning: " + code);
        }
        if (!isCompressed()) {
            RouterResult compressed = compress();
            if (compressed.outcome() != RouterOutcome.SUCCESS) {
                return compressed;
            }
            if (!isCompressed()) {
                return RouterResult.failed("space empty or not compressible: " + code);
            }
        }
        return lockCurrent(reason);
    }

    public synchronized RouterResult unlock() {
        if (!locked) {
            return RouterResult.ok().withMetadata("alreadyUnlocked", true);
        }
        locked = false;
        lockedState = null;
        lockedCodecId = null;
        lockReason = null;
        lockedAtNanos = 0L;
        return RouterResult.ok().withMetadata("alreadyUnlocked", false);
    }

    @Override
    public RouterResult push(SpaceRouter router, SpaceFragment fragment) {
        if (fragment == null) {
            return RouterResult.none();
        }
        if (locked) {
            return lockedFailure();
        }
        ensurePlain();
        com.prism.sdk.spi.FragmentMeta built = metaBuilder.buildMeta(fragment, meta);
        SpaceFragment normalized = built == null ? fragment : fragment.withMeta(built);
        RouterResult result = spaceA.push(router, normalized);
        compartment.refreshPlain(spaceA.fragments());
        compartment.recordAccess();
        return result;
    }

    @Override
    public RouterResult pull(SpaceRouter router) {
        compartment.recordAccess();
        SpaceQueryRouter query = router instanceof SpaceQueryRouter q ? q : SpaceQueryRouter.all();
        if (!isCompressed()) {
            return filter(spaceA.fragments(), query);
        }
        if (!locked && action() == CompressionAction.DECOMPRESS) {
            RouterResult result = decompress();
            if (result.outcome() == RouterOutcome.SUCCESS) {
                return filter(spaceA.fragments(), query);
            }
        }
        return filter(preview(), query).withMetadata("readMode", "preview");
    }

    /** 策略驱动的空闲压缩；热/过渡态或锁定态下不动作。返回是否发生了压缩。 */
    public boolean tick() {
        compartment.recordAccess();
        if (locked || action() != CompressionAction.COMPRESS) {
            return false;
        }
        RouterResult result = compress();
        return result.outcome() == RouterOutcome.SUCCESS
                && Boolean.TRUE.equals(result.metadata().get("applied"));
    }

    /** 显式压缩命令；锁定态返回失败。 */
    public synchronized RouterResult compress() {
        if (locked) {
            return lockedFailure();
        }
        if (isCompressed() || isTransitioning()) {
            return RouterResult.ok().withMetadata("applied", false);
        }
        byte[] packed = compartment.compress();
        if (packed.length == 0) {
            return RouterResult.ok().withMetadata("applied", false)
                    .withMetadata("reason", "empty");
        }
        SpaceFragment packedFragment = fragmentCodec.encode(spaceA.fragments()).length == 0
                ? null
                : withPackedAttributes(spaceA.fragments().get(0), packed);
        spaceB.clear();
        if (packedFragment != null) {
            spaceB.push(SpaceRouter.direct(), packedFragment);
        }
        spaceA.clear();
        compartment.clearPlain();
        return RouterResult.ok().withMetadata("applied", true);
    }

    /** 显式解压命令；锁定态返回失败。 */
    public synchronized RouterResult decompress() {
        if (locked) {
            return lockedFailure();
        }
        if (!isCompressed() || isTransitioning()) {
            return RouterResult.ok().withMetadata("applied", false);
        }
        List<SpaceFragment> restored = compartment.decompress();
        spaceA.clear();
        for (SpaceFragment fragment : restored) {
            spaceA.push(SpaceRouter.direct(), fragment);
        }
        spaceB.clear();
        compartment.clearPacked();
        return RouterResult.ok().withMetadata("applied", true);
    }

    /** 全部片段快照；压缩态下返回明文视图，供 store.flush 使用。 */
    public List<SpaceFragment> fragments() {
        return isCompressed() ? preview() : List.copyOf(spaceA.fragments());
    }

    public synchronized void clear() {
        if (locked) {
            return;
        }
        spaceA.clear();
        spaceB.clear();
        compartment.installPacked(new byte[0]);
    }

    private void ensurePlain() {
        if (isCompressed()) {
            decompress();
        }
    }

    private RouterResult lockedFailure() {
        return RouterResult.failed("space state locked: " + code)
                .withMetadata("lockedState", lockedState)
                .withMetadata("lockedCodecId", lockedCodecId);
    }

    private String currentCodecId() {
        if (fragmentCodec instanceof AdaptiveFragmentCodec adaptive) {
            List<SpaceFragment> source = isCompressed() ? preview() : spaceA.fragments();
            return adaptive.codecIdFor(source);
        }
        return fragmentCodec == null ? null : fragmentCodec.getClass().getSimpleName();
    }

    private List<SpaceFragment> preview() {
        byte[] packed = compartment.packedBytes();
        if (packed.length == 0) {
            return List.of();
        }
        byte[] raw = byteCodec.decompress(packed);
        return fragmentCodec.decode(raw);
    }

    private CompressionAction action() {
        return policyRegistry.decide(compartment.context(false, 0, Map.of(code,
                compartment.report(Map.of(), isHot(), 0))));
    }

    private boolean isHot() {
        CompressionStatusReport report = compartment.report(Map.of(), false, 0);
        return report.status() == CompressionStatus.COMPRESSED
                && report.accessesInWindow() >= hotThreshold
                && System.nanoTime() - report.lastAccessNanos() <= hotWindowNanos;
    }

    private boolean isCompressed() {
        return compartment.status() == CompressionStatus.COMPRESSED;
    }

    private boolean isTransitioning() {
        CompressionStatus status = compartment.status();
        return status == CompressionStatus.COMPRESSING
                || status == CompressionStatus.DECOMPRESSING;
    }

    private SpaceFragment withPackedAttributes(SpaceFragment template, byte[] packed) {
        SpaceFragment fragment = template.withPayload(packed.clone())
                .withAttribute("encoding", "gzip")
                .withAttribute("plainSize", String.valueOf(template.payload().toString().length()))
                .withAttribute("packedSize", String.valueOf(packed.length));
        return fragment;
    }

    private RouterResult filter(List<SpaceFragment> source, SpaceQueryRouter query) {
        ListHoldSpace view = new ListHoldSpace(code + "-VIEW", namespace);
        for (SpaceFragment fragment : source) {
            view.push(SpaceRouter.direct(), fragment);
        }
        return view.pull(query);
    }
}
