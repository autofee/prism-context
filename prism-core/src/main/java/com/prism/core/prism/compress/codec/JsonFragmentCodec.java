package com.prism.core.prism.compress.codec;

import com.prism.core.prism.compress.FragmentJson;
import com.prism.core.util.JsonCodec;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.FragmentCodec;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 基于 JsonCodec 的 FragmentCodec：一次成型的字节往返，适合小体量片段集合。 */
public class JsonFragmentCodec implements FragmentCodec {

    @Override
    public byte[] encode(List<SpaceFragment> fragments) {
        List<Object> items = new ArrayList<>();
        if (fragments != null) {
            for (SpaceFragment fragment : fragments) {
                items.add(FragmentJson.toMap(fragment));
            }
        }
        return JsonCodec.write(items).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<SpaceFragment> decode(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return List.of();
        }
        Object parsed = JsonCodec.read(new String(bytes, StandardCharsets.UTF_8));
        if (!(parsed instanceof List<?> list)) {
            return List.of();
        }
        List<SpaceFragment> out = new ArrayList<>();
        for (Object item : list) {
            out.add(FragmentJson.fromMap(item));
        }
        return out;
    }
}
