package com.prism.core.component.extractor;

import com.prism.core.model.Fragments;
import com.prism.core.util.JsonCodec;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.Extractor;
import com.prism.sdk.spi.SpaceComponent;

/** 从路由结果取首个片段，把字符串载荷解析为 JSON。 */
public class String2JsonExtractor implements Extractor, SpaceComponent {

    @Override
    public String code() {
        return "string2json";
    }

    @Override
    public SpaceFragment extract(RouterResult result) {
        if (result == null || result.fragments().isEmpty()) {
            return null;
        }
        SpaceFragment source = result.fragments().get(0);
        String text = String.valueOf(source.payload());
        Object json = JsonCodec.read(text);
        if (json == null) {
            return null;
        }
        return Fragments.of(source.meta().space(), source.meta().dataId(),
                "string2json", "JSON", json);
    }
}
