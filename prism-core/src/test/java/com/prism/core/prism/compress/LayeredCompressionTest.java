package com.prism.core.prism.compress;

import com.prism.core.prism.compress.CompressionPolicyRegistry;
import com.prism.core.prism.compress.codec.DefaultStreamCodec;
import com.prism.core.prism.compress.codec.GzipByteCodec;
import com.prism.core.prism.compress.codec.JsonFragmentCodec;
import com.prism.core.model.Fragments;
import com.prism.core.prism.LayeredCompressPrism;
import com.prism.core.space.DualSpace;
import com.prism.core.space.ListHoldSpace;
import com.prism.sdk.model.CompressionAction;
import com.prism.sdk.model.CompressionContext;
import com.prism.sdk.model.CompressionStatus;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.HeatCompressionPolicy;
import com.prism.sdk.spi.PrismRouter;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayeredCompressionTest {

    @Test
    void dualSpaceCompressReleasesPlainAndDecompressRestores() {
        DualSpace space = new DualSpace("LEAF");
        space.push(Fragments.of("LEAF", "d1", "src", "FACT", "hello world"));
        assertEquals(1, space.fragments().size());
        assertFalse(space.plainSpace().fragments().isEmpty());

        assertEquals(com.prism.sdk.model.RouterOutcome.SUCCESS, space.compress().outcome());
        assertEquals(CompressionStatus.COMPRESSED, space.status().status());
        assertTrue(space.plainSpace().fragments().isEmpty(), "明文内存应释放");
        assertEquals(1, space.packedSpace().fragments().size());
        assertEquals("hello world", String.valueOf(space.fragments().get(0).payload()));

        assertEquals(com.prism.sdk.model.RouterOutcome.SUCCESS, space.decompress().outcome());
        assertEquals(CompressionStatus.PLAIN, space.status().status());
        assertTrue(space.packedSpace().fragments().isEmpty(), "压缩内存应释放");
        assertEquals("hello world", String.valueOf(space.fragments().get(0).payload()));
    }

    @Test
    void parentOffloadAndRestoreRoundTripsAllFragments() {
        LayeredCompressPrism parent = prism("PARENT");
        LayeredCompressPrism child = prism("CHILD");
        parent.addChild(child);
        child.append(Fragments.of("CHILD", "d1", "src", "FACT", "alpha"));
        child.append(Fragments.of("CHILD", "d2", "src", "FACT", "beta"));

        RouterResult offload = parent.offloadChild(child, PrismRouter.direct());
        assertEquals(com.prism.sdk.model.RouterOutcome.SUCCESS, offload.outcome());
        assertTrue(parent.isOffloaded("CHILD"));
        assertTrue(child.pull(PrismRouter.all()).fragments().isEmpty(), "子层数据应释放");

        RouterResult restore = parent.restoreChild("CHILD", PrismRouter.direct());
        assertEquals(com.prism.sdk.model.RouterOutcome.SUCCESS, restore.outcome());
        assertFalse(parent.isOffloaded("CHILD"));
        List<SpaceFragment> fragments = child.pull(PrismRouter.all()).fragments();
        assertEquals(2, fragments.size());
        Map<String, Object> payloads = Map.of(
                fragments.get(0).meta().dataId(), fragments.get(0).payload(),
                fragments.get(1).meta().dataId(), fragments.get(1).payload());
        assertEquals("alpha", payloads.get("d1"));
        assertEquals("beta", payloads.get("d2"));
    }

    @Test
    void hotChildBlocksParentCompressionEvenWhenParentIdle() {
        LayeredCompressPrism parent = prism("PARENT");
        LayeredCompressPrism child = prism("CHILD");
        parent.addChild(child);
        child.append(Fragments.of("CHILD", "d1", "src", "FACT", "hot"));
        child.pull(PrismRouter.all());

        RouterResult result = parent.offloadChild(child, PrismRouter.direct());
        assertEquals("HOLD_SUBTREE_HOT", result.metadata().get("reason"));
        assertFalse(parent.isOffloaded("CHILD"));
        assertFalse(child.pull(PrismRouter.all()).fragments().isEmpty());
    }

    @Test
    void customPolicyViaSpiOverridesDecision() {
        CompressionPolicyRegistry registry = new CompressionPolicyRegistry();
        registry.register(new HeatCompressionPolicy() {
            @Override
            public String code() {
                return "always-compress";
            }

            @Override
            public int order() {
                return -100;
            }

            @Override
            public CompressionAction decide(CompressionContext ctx) {
                return ctx.status() == CompressionStatus.PLAIN
                        ? CompressionAction.COMPRESS
                        : CompressionAction.HOLD;
            }
        });

        DualSpace space = new DualSpace("LEAF", "LEAF", registry,
                new GzipByteCodec(), new JsonFragmentCodec(), 10L, 1L);
        space.push(Fragments.of("LEAF", "d1", "src", "FACT", "payload"));
        assertTrue(space.tick());
        assertEquals(CompressionStatus.COMPRESSED, space.status().status());
    }

    @Test
    void streamCodecRoundTripsFragmentsThroughGzip() throws IOException {
        DefaultStreamCodec codec = new DefaultStreamCodec();
        List<SpaceFragment> fragments = List.of(
                Fragments.of("S", "d1", "src", "FACT", "one"),
                Fragments.of("S", "d2", "src", "FACT", "two"));

        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        java.io.OutputStream gz = codec.encode(compressed);
        codec.writeFragments(gz, fragments);
        gz.close();
        ByteArrayInputStream source = new ByteArrayInputStream(compressed.toByteArray());
        List<SpaceFragment> decoded = new java.util.ArrayList<>();
        codec.readFragments(codec.decode(source), decoded::add);
        assertEquals(2, decoded.size());
        assertEquals("one", String.valueOf(decoded.get(0).payload()));
    }

    private LayeredCompressPrism prism(String code) {
        return new LayeredCompressPrism(code, new ListHoldSpace(code));
    }
}
