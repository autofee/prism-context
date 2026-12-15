package com.prism.core.component.extractor;

import com.prism.core.model.Fragments;
import com.prism.core.util.JsonCodec;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.Extractor;
import com.prism.sdk.spi.SpaceComponent;

/** 从路由结果取首个片段，把对象载荷序列化为 JSON 字符串。 */
public class Object2JsonExtractor implements Extractor, SpaceComponent {

    @Override
    public String code() {
        return "object2json";
    }

    @Override
    public SpaceFragment extract(RouterResult result) {
        if (result == null || result.fragments().isEmpty()) {
            return null;
        }
        SpaceFragment source = result.fragments().get(0);
        Object payload = source.payload();
        if (payload instanceof String s) {
            return null;
        }
        return Fragments.of(source.meta().space(), source.meta().dataId(),
                "object2json", "JSON", JsonCodec.write(payload));
    }
}
