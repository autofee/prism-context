package com.prism.core.model;

import com.prism.sdk.spi.SpaceMeta;

import java.util.Objects;

/** SpaceMeta 默认实现。 */
public record DefaultSpaceMeta(
        String code,
        String name,
        String namespace,
        int rank,
        boolean readonly) implements SpaceMeta {

    public DefaultSpaceMeta {
        code = Objects.requireNonNull(code, "code");
        if (name == null || name.isBlank()) {
            name = code;
        }
        if (namespace == null || namespace.isBlank()) {
            namespace = code;
        }
    }

    public static DefaultSpaceMeta of(String code) {
        return new DefaultSpaceMeta(code, code, code, 0, false);
    }
}
