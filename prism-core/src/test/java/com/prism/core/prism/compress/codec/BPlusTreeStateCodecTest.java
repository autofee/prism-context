package com.prism.core.prism.compress.codec;

import com.prism.core.model.Fragments;
import com.prism.core.prism.compress.state.MetaStateResolver;
import com.prism.core.prism.compress.state.StateCodecRegistry;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceState;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BPlusTreeStateCodecTest {

    @Test
    void encodesDecodesAndFindsByTermId() {
        List<SpaceFragment> fragments = fragments(40, 1L, 1000L);
        BPlusTreeStateCodec codec = new BPlusTreeStateCodec(4);

        assertTrue(codec.supports(fragments));
        byte[] body = codec.encode(fragments);
        List<SpaceFragment> restored = codec.decode(body);

        assertEquals(fragments.size(), restored.size());
        for (int i = 0; i < fragments.size(); i++) {
            assertEquals(fragments.get(i).meta().dataId(), restored.get(i).meta().dataId());
            assertEquals(String.valueOf(fragments.get(i).payload()), String.valueOf(restored.get(i).payload()));
            assertEquals(fragments.get(i).meta().attributes(), restored.get(i).meta().attributes());
        }

        SpaceFragment found = codec.find(body, "a23");
        assertNotNull(found);
        assertEquals("23,24", String.valueOf(found.payload()));
    }

    @Test
    void adaptiveRegistryPrefersBplusForLargePackedFragments() {
        StateCodecRegistry registry = new StateCodecRegistry();

        assertEquals("bplus-tree", registry.forState(SpaceState.PACKED, fragments(16, 1L, 1000L)).id());
        assertEquals("bitpack-delta", registry.forState(SpaceState.PACKED, fragments(2, 1L, 1000L)).id());
    }

    private static List<SpaceFragment> fragments(int count, long df, long docCount) {
        List<SpaceFragment> fragments = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            String term = String.format("a%02d", i);
            fragments.add(Fragments.of("b1", term, "b1", "term", i + "," + (i + 1))
                    .withAttribute(MetaStateResolver.ATTR_DF, String.valueOf(df))
                    .withAttribute(MetaStateResolver.ATTR_DOC_COUNT, String.valueOf(docCount)));
        }
        return fragments;
    }
}
