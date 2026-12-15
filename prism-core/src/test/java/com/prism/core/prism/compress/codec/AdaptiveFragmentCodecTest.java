package com.prism.core.prism.compress.codec;

import com.prism.core.model.Fragments;
import com.prism.core.prism.compress.CompressionPolicyRegistry;
import com.prism.core.prism.compress.state.MetaStateResolver;
import com.prism.core.space.DualSpace;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceState;
import com.prism.sdk.spi.SpaceRouter;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdaptiveFragmentCodecTest {

    @Test
    void denseNumericFragmentUsesBitmapState() {
        SpaceFragment fragment = numericFragment("1,2,3,10", 8L, 10L);
        MetaStateResolver resolver = new MetaStateResolver();

        assertEquals(SpaceState.BITMAP, resolver.resolve(List.of(fragment), false));
        assertRoundTrip(List.of(fragment));
    }

    @Test
    void sparseNumericFragmentUsesPackedState() {
        SpaceFragment fragment = numericFragment("1,2,3,10", 1L, 1000L);
        MetaStateResolver resolver = new MetaStateResolver();

        assertEquals(SpaceState.PACKED, resolver.resolve(List.of(fragment), false));
        assertRoundTrip(List.of(fragment));
    }

    @Test
    void textFragmentOrHotFragmentUsesPlainState() {
        SpaceFragment text = Fragments.of("b1", "a5", "b1", "term", "hello world");
        MetaStateResolver resolver = new MetaStateResolver();

        assertEquals(SpaceState.PLAIN, resolver.resolve(List.of(text), false));
        assertEquals(SpaceState.PLAIN, resolver.resolve(List.of(numericFragment("1,2", 9L, 10L)), true));
        assertRoundTrip(List.of(text));
    }

    @Test
    void dualSpaceCanCarryAdaptiveStateCodec() {
        DualSpace space = new DualSpace("b1", new CompressionPolicyRegistry(),
                new IdentityByteCodec(), new AdaptiveFragmentCodec());
        space.push(SpaceRouter.direct(), numericFragment("1,2,3,10", 8L, 10L));

        assertEquals(com.prism.sdk.model.RouterOutcome.SUCCESS, space.compress().outcome());
        assertEquals("1,2,3,10", String.valueOf(space.fragments().get(0).payload()));
        assertEquals(com.prism.sdk.model.RouterOutcome.SUCCESS, space.decompress().outcome());
        assertEquals("1,2,3,10", String.valueOf(space.fragments().get(0).payload()));
    }

    private static SpaceFragment numericFragment(String payload, long df, long docCount) {
        return Fragments.of("b1", "a5", "b1", "term", payload)
                .withAttribute(MetaStateResolver.ATTR_DF, String.valueOf(df))
                .withAttribute(MetaStateResolver.ATTR_DOC_COUNT, String.valueOf(docCount));
    }

    private static void assertRoundTrip(List<SpaceFragment> fragments) {
        AdaptiveFragmentCodec codec = new AdaptiveFragmentCodec();
        List<SpaceFragment> restored = codec.decode(codec.encode(fragments));
        assertEquals(fragments.size(), restored.size());
        for (int i = 0; i < fragments.size(); i++) {
            assertEquals(String.valueOf(fragments.get(i).payload()), String.valueOf(restored.get(i).payload()));
            assertEquals(fragments.get(i).meta().dataId(), restored.get(i).meta().dataId());
            assertEquals(fragments.get(i).meta().attributes(), restored.get(i).meta().attributes());
        }
    }
}
