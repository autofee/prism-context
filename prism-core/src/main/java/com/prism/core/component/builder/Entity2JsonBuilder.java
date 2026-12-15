package com.prism.core.component.builder;

import com.prism.core.model.Fragments;
import com.prism.core.util.JsonCodec;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.BuildStep;
import com.prism.sdk.spi.Builder;
import com.prism.sdk.spi.SpaceComponent;

import java.util.List;

/** 实体对象 → JSON 字符串，实现为单步 Builder。 */
public class Entity2JsonBuilder implements Builder, SpaceComponent {

    @Override
    public String code() {
        return "entity2json";
    }

    private final BuildStep step = (fragment, previous) -> {
        Object payload = fragment.payload();
        if (payload instanceof String s) {
            return null;
        }
        return Fragments.of(fragment.meta().space(), fragment.meta().dataId(),
                "entity2json", "JSON", JsonCodec.write(payload));
    };

    @Override
    public List<BuildStep> steps() {
        return List.of(step);
    }
}
