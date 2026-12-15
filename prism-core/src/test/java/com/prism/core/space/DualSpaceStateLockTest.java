package com.prism.core.space;

import com.prism.core.model.Fragments;
import com.prism.core.prism.LayeredCompressPrism;
import com.prism.sdk.model.CompressionStatus;
import com.prism.sdk.model.RouterOutcome;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceState;
import com.prism.sdk.spi.PrismRouter;
import com.prism.sdk.spi.SpaceRouter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DualSpaceStateLockTest {

    @Test
    void lockCurrentOnPlainBlocksMutationAndAllowsRead() {
        DualSpace space = new DualSpace("LOCK-PLAIN");
        space.push(Fragments.of("LOCK-PLAIN", "d1", "src", "FACT", "hello"));

        RouterResult lock = space.lockCurrent("freeze");
        assertEquals(RouterOutcome.SUCCESS, lock.outcome());
        assertTrue(space.isLocked());
        assertEquals(SpaceState.PLAIN, space.lockedState());
        assertEquals("freeze", space.lockReason());
        assertTrue(space.status().locked());
        assertEquals(SpaceState.PLAIN, space.status().lockedState());

        assertEquals(RouterOutcome.FAILED,
                space.push(Fragments.of("LOCK-PLAIN", "d2", "src", "FACT", "x")).outcome());
        assertEquals(RouterOutcome.FAILED, space.compress().outcome());
        assertFalse(space.tick());
        assertEquals(SpaceState.PLAIN, space.lockedState());
        assertEquals("hello", String.valueOf(
                space.pull(SpaceRouter.all()).fragments().get(0).payload()));

        assertEquals(RouterOutcome.SUCCESS, space.unlock().outcome());
        assertFalse(space.isLocked());
        assertEquals(RouterOutcome.SUCCESS, space.compress().outcome());
        assertEquals(CompressionStatus.COMPRESSED, space.status().status());
    }

    @Test
    void lockCompressedFreezesPackedStateAndReadsViaPreview() {
        DualSpace space = new DualSpace("LOCK-PACKED");
        space.push(Fragments.of("LOCK-PACKED", "d1", "src", "FACT", "hello"));

        assertEquals(RouterOutcome.SUCCESS, space.lockCompressed().outcome());
        assertTrue(space.isLocked());
        assertEquals(SpaceState.PACKED, space.lockedState());
        assertEquals(CompressionStatus.COMPRESSED, space.status().status());

        RouterResult decompress = space.decompress();
        assertEquals(RouterOutcome.FAILED, decompress.outcome());
        assertTrue(decompress.statusMsg().contains("space state locked"));
        assertEquals(CompressionStatus.COMPRESSED, space.status().status());

        RouterResult read = space.pull(SpaceRouter.all());
        assertEquals(RouterOutcome.SUCCESS, read.outcome());
        assertEquals("hello", String.valueOf(read.fragments().get(0).payload()));
        assertEquals("preview", read.metadata().get("readMode"));
        assertEquals(CompressionStatus.COMPRESSED, space.status().status());

        assertEquals(RouterOutcome.SUCCESS, space.unlock().outcome());
        assertEquals(RouterOutcome.SUCCESS, space.decompress().outcome());
        assertEquals(CompressionStatus.PLAIN, space.status().status());
    }

    @Test
    void lockedChildAndAncestorAreExcludedFromCrossLayerOffload() {
        LayeredCompressPrism grand = new LayeredCompressPrism("GRAND", new ListHoldSpace("GRAND"));
        LayeredCompressPrism parent = new LayeredCompressPrism("PARENT", new ListHoldSpace("PARENT"));
        DualSpace childSpace = new DualSpace("CHILD");
        LayeredCompressPrism child = new LayeredCompressPrism("CHILD", childSpace);
        grand.addChild(parent);
        parent.addChild(child);
        child.append(Fragments.of("CHILD", "d1", "src", "FACT", "alpha"));
        assertEquals(RouterOutcome.SUCCESS, childSpace.lockCompressed().outcome());
        assertTrue(child.status().locked());
        assertTrue(child.containsLockedState());

        RouterResult direct = parent.offloadChild(child, PrismRouter.direct());
        assertEquals(RouterOutcome.SUCCESS, direct.outcome());
        assertEquals("STATE_LOCKED", direct.metadata().get("reason"));
        assertFalse(parent.isOffloaded("CHILD"));
        assertFalse(child.pull(PrismRouter.all()).fragments().isEmpty());

        RouterResult ancestor = grand.offloadChild(parent, PrismRouter.direct());
        assertEquals(RouterOutcome.SUCCESS, ancestor.outcome());
        assertEquals("STATE_LOCKED", ancestor.metadata().get("reason"));
        assertFalse(grand.isOffloaded("PARENT"));
    }
}
