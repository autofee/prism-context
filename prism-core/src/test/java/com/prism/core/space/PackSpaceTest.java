package com.prism.core.space;

import com.prism.core.component.builder.Json2EntityBuilder;
import com.prism.core.model.Fragments;
import com.prism.core.space.component.BuildSpace;
import com.prism.core.space.component.CompressSpace;
import com.prism.core.component.compresser.ZipCompresser;
import com.prism.core.spi.ComponentSpace;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.SpaceRouter;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackSpaceTest {

    @Test
    void attachAndDetachComponentSubspacesWithoutChangingMainSpace() {
        BasicPackSpace pack = new BasicPackSpace("PACK", new ListHoldSpace("PACK-MAIN"));
        BuildSpace build = new BuildSpace(new Json2EntityBuilder());
        CompressSpace compress = new CompressSpace(new ZipCompresser());

        pack.attach(build).attach(compress);
        assertTrue(pack.isAttached("json2entity"));
        assertTrue(pack.isAttached("zip"));
        assertEquals(2, pack.subspaces().size());

        pack.detach("zip");
        assertFalse(pack.isAttached("zip"));
        assertEquals(1, pack.subspaces().size());
    }

    @Test
    void pushReachesMainAndAttachedComponentSpaces() {
        BasicPackSpace pack = new BasicPackSpace("PACK", new ListHoldSpace("PACK-MAIN"));
        BuildSpace build = new BuildSpace(new Json2EntityBuilder());
        pack.attach(build);

        SpaceFragment fragment = Fragments.of("PACK", "d1", "src", "FACT", "{\"k\":1}");
        RouterResult result = pack.push(SpaceRouter.direct(), fragment);
        assertEquals(com.prism.sdk.model.RouterOutcome.SUCCESS, result.outcome());

        List<SpaceFragment> mainPull = pack.mainSpace().pull(SpaceRouter.all()).fragments();
        assertEquals(1, mainPull.size());
        List<SpaceFragment> buildPull = build.pull(SpaceRouter.all()).fragments();
        assertEquals(1, buildPull.size());
    }
}
