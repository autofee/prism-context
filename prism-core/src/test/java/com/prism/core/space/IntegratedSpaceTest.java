package com.prism.core.space;

import com.prism.core.model.Fragments;
import com.prism.core.meta.SequentialMetaBuilder;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceQueryRouter;
import com.prism.sdk.spi.FragmentMeta;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IntegratedSpaceTest {

    @Test
    void listSpaceStoresInListAndReadsByIndex() {
        ListSpace space = new ListSpace("LIST");
        space.push(Fragments.of("LIST", "a", "src", "FACT", "hello"));
        space.push(Fragments.of("LIST", "b", "src", "FACT", "world"));

        assertTrue(space.data() instanceof List);
        assertEquals(List.of("hello", "world"), space.items());
        assertEquals(2, space.metas().size());
        assertEquals(0, space.metas().get(0).attributes().get("index"));
        assertEquals(1, space.metas().get(1).attributes().get("index"));
        assertEquals("world", space.pull(SpaceQueryRouter.byId("b")).fragments().get(0).payload());
        assertEquals(List.of("hello", "world"), space.slice(0, 2));
    }

    @Test
    void listSpaceExpandsCollectionIntoMultipleMetas() {
        ListSpace space = new ListSpace("LIST");
        space.push(Fragments.of("LIST", "c", "src", "FACT", List.of("x", "y", "z")));

        assertEquals(List.of("x", "y", "z"), space.items());
        assertEquals(3, space.metas().size());
    }

    @Test
    void mapSpaceUsesPrefixedKeyInMeta() {
        MapSpace space = new MapSpace("MAP", "MAP",
                new SequentialMetaBuilder("seq", 0, "data"));
        space.push(Fragments.of("MAP", "k1", "src", "FACT", Map.of("k1", "v1", "k2", "v2")));

        assertEquals(Map.of("data.k1", "v1", "data.k2", "v2"), space.data());
        assertTrue(space.metas().stream()
                .anyMatch(m -> "data.k1".equals(m.attributes().get("key"))));
        assertTrue(space.metas().stream()
                .anyMatch(m -> "data.k2".equals(m.attributes().get("key"))));
        assertEquals("v1", space.pull(SpaceQueryRouter.byId("k1")).fragments().get(0).payload());
        assertEquals(Map.of("k1", "v1", "k2", "v2"), space.entries());
    }

    @Test
    void setSpaceDeduplicatesByPayloadAndIndexesSizePlusOne() {
        SetSpace space = new SetSpace("SET");
        space.push(Fragments.of("SET", "a", "src", "FACT", "same"));
        space.push(Fragments.of("SET", "b", "src", "FACT", "same"));
        space.push(Fragments.of("SET", "c", "src", "FACT", "other"));

        assertTrue(space.data() instanceof Set);
        assertEquals(Set.of("same", "other"), space.data());
        assertEquals(2, space.metas().size());
        List<FragmentMeta> metas = space.metas();
        assertEquals(1, metas.get(0).attributes().get("index"));
        assertEquals(2, metas.get(1).attributes().get("index"));
        assertEquals("other", space.fragments().get(1).payload());
    }

    @Test
    void pushIsSynchronized() throws Exception {
        assertTrue(java.lang.reflect.Modifier.isSynchronized(
                ListSpace.class.getMethod("push", com.prism.sdk.spi.SpaceRouter.class, SpaceFragment.class).getModifiers()));
        assertTrue(java.lang.reflect.Modifier.isSynchronized(
                MapSpace.class.getMethod("push", com.prism.sdk.spi.SpaceRouter.class, SpaceFragment.class).getModifiers()));
        assertTrue(java.lang.reflect.Modifier.isSynchronized(
                SetSpace.class.getMethod("push", com.prism.sdk.spi.SpaceRouter.class, SpaceFragment.class).getModifiers()));
    }
}
