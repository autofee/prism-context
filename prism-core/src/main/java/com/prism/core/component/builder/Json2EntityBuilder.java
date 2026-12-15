package com.prism.core.component.builder;

import com.prism.core.model.Fragments;
import com.prism.core.util.JsonCodec;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.BuildStep;
import com.prism.sdk.spi.Builder;
import com.prism.sdk.spi.SpaceComponent;

import java.util.List;

/** JSON 字符串 → 实体对象（Map），实现为单步 Builder。 */
public class Json2EntityBuilder implements Builder, SpaceComponent {

    @Override
    public String code() {
        return "json2entity";
    }

    private final BuildStep step = (fragment, previous) -> {
        Object payload = fragment.payload();
        Object entity = payload instanceof String s ? JsonCodec.read(s) : payload;
        if (entity == null) {
            return null;
        }
        return Fragments.of(fragment.meta().space(), fragment.meta().dataId(),
                "json2entity", "ENTITY", entity);
    };

    @Override
    public List<BuildStep> steps() {
        return List.of(step);
    }
}
