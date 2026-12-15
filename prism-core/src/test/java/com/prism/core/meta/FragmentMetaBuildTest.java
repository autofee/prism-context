package com.prism.core.meta;

import com.prism.core.model.DefaultSpaceMeta;
import com.prism.core.space.DualSpace;
import com.prism.core.space.ListHoldSpace;
import com.prism.core.space.SetHoldSpace;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.FragmentMeta;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FragmentMetaBuildTest {

    @Test
    void listSpaceBuildsMetaForRawFragment() {
        ListHoldSpace space = new ListHoldSpace("RAW");
        space.push(SpaceFragment.of(null, "hello"));

        SpaceFragment stored = space.fragments().get(0);
        assertEquals("RAW", stored.meta().space().code());
        assertEquals("data-1", stored.meta().dataId());
        assertEquals("RAW", stored.meta().sourceId());
        assertEquals("FRAGMENT", stored.meta().tag());
        assertTrue(stored.meta().timestamp() > 0L);
        assertEquals(3, stored.meta().ttl());
        assertTrue(stored.meta().isProcessedBy("RAW"));
    }

    @Test
    void existingIdentityIsPreserved() {
        ListHoldSpace space = new ListHoldSpace("DEST");
        FragmentMeta original = new com.prism.core.model.DefaultFragmentMeta(
                DefaultSpaceMeta.of("ORIGIN"), "keep-id", "trace-src", "FACT",
                100L, 7, 0.8d, true, List.of("ORIGIN", "MID"), Map.of("k", "v"));

        space.push(SpaceFragment.of(original, "payload"));

        SpaceFragment stored = space.fragments().get(0);
        assertEquals("ORIGIN", stored.meta().space().code());
        assertEquals("keep-id", stored.meta().dataId());
        assertEquals("trace-src", stored.meta().sourceId());
        assertEquals("FACT", stored.meta().tag());
        assertEquals(100L, stored.meta().timestamp());
        assertEquals(7, stored.meta().ttl());
        assertEquals(0.8d, stored.meta().confidence());
        assertTrue(stored.meta().broadcastable());
        assertEquals(List.of("ORIGIN", "MID", "DEST"), stored.meta().processedBy());
        assertEquals("v", stored.meta().attributes().get("k"));
    }

    @Test
    void threeDataIdStrategiesProduceExpectedShapes() {
        DefaultSpaceMeta space = DefaultSpaceMeta.of("S");
        SpaceFragment raw = SpaceFragment.of(null, "text");

        assertTrue(new SequentialMetaBuilder().buildMeta(raw, space).dataId().matches("data-\\d+"));
        assertTrue(new HashMetaBuilder().buildMeta(raw, space).dataId().startsWith("hash-"));
        assertTrue(new UuidMetaBuilder().buildMeta(raw, space).dataId().matches(
                "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"));
    }

    @Test
    void hashBuilderIsIdempotentForSamePayload() {
        HashMetaBuilder builder = new HashMetaBuilder();
        DefaultSpaceMeta space = DefaultSpaceMeta.of("S");
        String a = builder.buildMeta(SpaceFragment.of(null, "same"), space).dataId();
        String b = builder.buildMeta(SpaceFragment.of(null, "same"), space).dataId();
        String c = builder.buildMeta(SpaceFragment.of(null, "other"), space).dataId();
        assertEquals(a, b);
        assertFalse(a.equals(c));
    }

    @Test
    void customBuilderWithLowerOrderWinsInRegistry() {
        FragmentMetaBuilderRegistry registry = new FragmentMetaBuilderRegistry();
        registry.register(new AbstractFragmentMetaBuilder("custom", -100, "") {
            @Override
            protected String generateDataId(SpaceFragment fragment, com.prism.sdk.spi.SpaceMeta spaceMeta) {
                return "custom-id";
            }
        });
        assertEquals("custom-id", registry.first().buildMeta(
                SpaceFragment.of(null, "x"), DefaultSpaceMeta.of("S")).dataId());
    }

    @Test
    void dualSpaceBuildsMetaForRawFragment() {
        DualSpace space = new DualSpace("LEAF");
        space.push(SpaceFragment.of(null, "plain"));

        SpaceFragment stored = space.fragments().get(0);
        assertEquals("LEAF", stored.meta().space().code());
        assertEquals("data-1", stored.meta().dataId());
    }

    @Test
    void configuredPrefixIsUsedForDataId() {
        DefaultSpaceMeta space = DefaultSpaceMeta.of("S");
        SequentialMetaBuilder sequential = new SequentialMetaBuilder("seq", 0, "SEQ#");
        HashMetaBuilder hash = new HashMetaBuilder("h", 10, "H#");
        UuidMetaBuilder uuid = new UuidMetaBuilder("u", 20, "U#");

        assertTrue(sequential.buildMeta(SpaceFragment.of(null, "x"), space).dataId().startsWith("SEQ#"));
        assertTrue(hash.buildMeta(SpaceFragment.of(null, "x"), space).dataId().startsWith("H#"));
        assertTrue(uuid.buildMeta(SpaceFragment.of(null, "x"), space).dataId().startsWith("U#"));
    }

    @Test
    void setSpaceBuildsMetaBeforeDeduplication() {
        SetHoldSpace space = new SetHoldSpace("SET");
        assertEquals("data-1", space.push(SpaceFragment.of(null, "a")).fragments().get(0).meta().dataId());
        assertEquals("data-2", space.push(SpaceFragment.of(null, "b")).fragments().get(0).meta().dataId());
    }
}
