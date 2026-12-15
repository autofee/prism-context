package com.prism.core.prism.compress.state;

import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.model.SpaceState;
import com.prism.sdk.spi.FragmentMeta;

import java.util.List;

/**
 * 基于 meta 的自适应状态判定：热则明文；非整数则明文；
 * df/docCount 达到阈值的稠密词用 BITMAP，其余用 PACKED。
 */
public class MetaStateResolver {

    public static final String ATTR_DF = "df";
    public static final String ATTR_DOC_COUNT = "docCount";

    private final double bitmapRatio;

    public MetaStateResolver() {
        this(0.07d);
    }

    public MetaStateResolver(double bitmapRatio) {
        this.bitmapRatio = bitmapRatio;
    }

    public SpaceState resolve(List<SpaceFragment> fragments, boolean hot) {
        if (hot || fragments == null || fragments.isEmpty()) {
            return SpaceState.PLAIN;
        }
        if (!StateCodecs.numeric(fragments)) {
            return SpaceState.PLAIN;
        }
        FragmentMeta meta = fragments.get(0).meta();
        long df = longAttribute(meta, ATTR_DF);
        long docCount = longAttribute(meta, ATTR_DOC_COUNT);
        if (df > 0L && docCount > 0L && (double) df / (double) docCount >= bitmapRatio) {
            return SpaceState.BITMAP;
        }
        return SpaceState.PACKED;
    }

    private static long longAttribute(FragmentMeta meta, String key) {
        Object value = meta.attributes().get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return -1L;
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return -1L;
        }
    }
}
