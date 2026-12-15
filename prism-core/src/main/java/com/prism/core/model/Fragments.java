package com.prism.core.model;

import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.FragmentMeta;
import com.prism.sdk.spi.SpaceMeta;

import java.util.List;
import java.util.Map;

/** SpaceFragment 构造助手，绑定 core 的 meta 实现。 */
public final class Fragments {

    private Fragments() {
    }

    public static SpaceFragment of(String spaceCode, String dataId, String sourceId,
                                   String tag, Object payload) {
        return of(DefaultSpaceMeta.of(spaceCode), dataId, sourceId, tag, payload);
    }

    public static SpaceFragment of(SpaceMeta space, String dataId, String sourceId,
                                   String tag, Object payload) {
        FragmentMeta meta = new DefaultFragmentMeta(space, dataId, sourceId, tag,
                System.currentTimeMillis(), 3, 1.0d, false,
                List.of(space.code()), Map.of());
        return SpaceFragment.of(meta, payload);
    }
}
