package com.prism.core.meta;

import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.SpaceMeta;

import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

/** 内容 hash 型 dataId：相同载荷得到相同 id，便于幂等与去重。 */
public class HashMetaBuilder extends AbstractFragmentMetaBuilder {

    public HashMetaBuilder() {
        this("hash", 10, "hash-");
    }

    public HashMetaBuilder(String code, int order, String prefix) {
        super(code, order, prefix);
    }

    @Override
    protected String generateDataId(SpaceFragment fragment, SpaceMeta spaceMeta) {
        Object payload = fragment.payload();
        CRC32 crc = new CRC32();
        crc.update(payload == null ? new byte[0] : String.valueOf(payload).getBytes(StandardCharsets.UTF_8));
        return Long.toHexString(crc.getValue());
    }
}
