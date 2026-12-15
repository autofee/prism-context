package com.prism.sdk.model;

import com.prism.sdk.spi.SpaceRouter;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 空间查询路由：表达空间查询条件，同时作为一种 SpaceRouter。 */
public record SpaceQueryRouter(
        String id,
        Set<String> tags,
        String keyword,
        int limit,
        Map<String, Object> filters) implements SpaceRouter {

    public SpaceQueryRouter {
        tags = tags == null ? Set.of() : Set.copyOf(tags);
        filters = filters == null ? Map.of() : Map.copyOf(filters);
    }

    public static SpaceQueryRouter byId(String id) {
        return new SpaceQueryRouter(id, Set.of(), "", 1, Map.of());
    }

    public static SpaceQueryRouter all() {
        return new SpaceQueryRouter(null, Set.of(), "", Integer.MAX_VALUE, Map.of());
    }

    public static SpaceQueryRouter of(String keyword, int limit) {
        return new SpaceQueryRouter(null, Set.of(), keyword,
                limit > 0 ? limit : Integer.MAX_VALUE, Map.of());
    }

    public static SpaceQueryRouter of(Set<String> tags, String keyword, int limit) {
        return new SpaceQueryRouter(null,
                tags == null ? Set.of() : new LinkedHashSet<>(tags),
                keyword, limit > 0 ? limit : Integer.MAX_VALUE,
                Map.of());
    }

    public List<String> tagList() {
        return List.copyOf(tags);
    }
}
