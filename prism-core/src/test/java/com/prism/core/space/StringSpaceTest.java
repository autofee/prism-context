package com.prism.core.space;

import com.prism.core.model.Fragments;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceQueryRouter;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StringSpaceTest {

    @Test
    void pushConcatenatesPayloadsAndSliceRestoresByRange() {
        StringSpace space = new StringSpace("TEXT");
        space.push(Fragments.of("TEXT", "a", "src", "FACT", "hello "));
        space.push(Fragments.of("TEXT", "b", "src", "FACT", "world"));

        assertEquals("hello world", space.content());
        assertEquals(2, space.index().size());

        SpaceFragment first = space.index().get(0);
        assertEquals(0, first.meta().attributes().get("start"));
        assertEquals(6, first.meta().attributes().get("length"));
        assertEquals("hello ", String.valueOf(space.slice(first).payload()));

        SpaceFragment second = space.index().get(1);
        assertEquals(6, second.meta().attributes().get("start"));
        assertEquals(5, second.meta().attributes().get("length"));
        assertEquals("world", String.valueOf(space.slice(second).payload()));
    }

    @Test
    void pullReturnsSlicedPayloadsAndSupportsIdQuery() {
        StringSpace space = new StringSpace("TEXT");
        space.push(Fragments.of("TEXT", "a", "src", "FACT", "alpha"));
        space.push(Fragments.of("TEXT", "b", "src", "FACT", "beta"));

        List<SpaceFragment> all = space.pull(SpaceQueryRouter.all()).fragments();
        assertEquals(List.of("alpha", "beta"),
                all.stream().map(f -> String.valueOf(f.payload())).toList());

        List<SpaceFragment> one = space.pull(SpaceQueryRouter.byId("b")).fragments();
        assertEquals(1, one.size());
        assertEquals("beta", String.valueOf(one.get(0).payload()));
    }

    @Test
    void clearReleasesContinuousContent() {
        StringSpace space = new StringSpace("TEXT");
        space.push(Fragments.of("TEXT", "a", "src", "FACT", "payload"));
        space.clear();
        assertEquals("", space.content());
        assertTrue(space.index().isEmpty());
    }
}
