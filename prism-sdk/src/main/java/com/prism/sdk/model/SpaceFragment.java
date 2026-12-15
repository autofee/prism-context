package com.prism.sdk.model;

import com.prism.sdk.spi.FragmentMeta;

/** 空间片段：空间元数据 + 任意载荷。 */
public record SpaceFragment(FragmentMeta meta, Object payload) {

    public static SpaceFragment of(FragmentMeta meta, Object payload) {
        return new SpaceFragment(meta, payload);
    }

    public String id() {
        return meta.space().code() + ":" + meta.dataId();
    }

    public SpaceFragment withPayload(Object payload) {
        return of(meta, payload);
    }

    public SpaceFragment withMeta(FragmentMeta newMeta) {
        return of(newMeta, payload);
    }

    public SpaceFragment withBroadcastable(boolean value) {
        return of(meta.withBroadcastable(value), payload);
    }

    public SpaceFragment withTtl(int ttl) {
        return of(meta.withTtl(ttl), payload);
    }

    public SpaceFragment withAttribute(String key, Object value) {
        return of(meta.withAttribute(key, value), payload);
    }

    public SpaceFragment markProcessed(String code) {
        return of(meta.markProcessed(code), payload);
    }

    public SpaceFragment decrementTtl() {
        return of(meta.decrementTtl(), payload);
    }
}
