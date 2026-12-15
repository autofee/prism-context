package com.prism.sdk.model;

import com.prism.sdk.spi.Router;
import com.prism.sdk.spi.SpaceRouter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** SDK 统一结果载体：片段输出 + 路由条件 + 结果状态 + 元数据。 */
public record RouterResult(
        List<SpaceFragment> fragments,
        Router router,
        RouterOutcome outcome,
        Map<String, Object> metadata) {

    public RouterResult {
        fragments = fragments == null ? List.of() : List.copyOf(fragments);
        router = router == null ? SpaceRouter.direct() : router;
        outcome = outcome == null ? RouterOutcome.PENDING : outcome;
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    /** 兼容旧调用：默认成功结果。 */
    public RouterResult(List<SpaceFragment> fragments, Router router, Map<String, Object> metadata) {
        this(fragments, router, RouterOutcome.SUCCESS, metadata);
    }

    public static RouterResult ok() {
        return ok(List.of());
    }

    public static RouterResult ok(List<SpaceFragment> fragments) {
        return new RouterResult(fragments, SpaceRouter.direct(), RouterOutcome.SUCCESS, Map.of());
    }

    public static RouterResult ok(SpaceFragment fragment) {
        return ok(List.of(fragment));
    }

    public static RouterResult empty() {
        return ok(List.of());
    }

    /** 不查询数据、不产生片段。 */
    public static RouterResult none() {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("reason", "none");
        return new RouterResult(List.of(), SpaceRouter.none(), RouterOutcome.SUCCESS, metadata);
    }

    /** 不查询数据，但保留触发它的源片段，便于追踪。 */
    public static RouterResult none(SpaceFragment source) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("reason", "none");
        if (source != null) {
            metadata.put("source", source);
        }
        return new RouterResult(List.of(), SpaceRouter.none(), RouterOutcome.SUCCESS, metadata);
    }

    public static RouterResult of(List<SpaceFragment> fragments, RouterOutcome outcome) {
        return new RouterResult(fragments, SpaceRouter.direct(), outcome, Map.of());
    }

    public static RouterResult failed(String reason) {
        return withReason(RouterOutcome.FAILED, reason);
    }

    public static RouterResult aborted(String reason) {
        return withReason(RouterOutcome.ABORTED, reason);
    }

    public static RouterResult pending(String reason) {
        return withReason(RouterOutcome.PENDING, reason);
    }

    public static RouterResult fallback(String reason) {
        return withReason(RouterOutcome.FALLBACK, reason);
    }

    private static RouterResult withReason(RouterOutcome outcome, String reason) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        if (reason != null) {
            metadata.put("reason", reason);
        }
        return new RouterResult(List.of(), SpaceRouter.direct(), outcome, metadata);
    }

    public String statusMsg() {
        Object reason = metadata.get("reason");
        return reason == null ? "" : String.valueOf(reason);
    }

    public RouterResult withOutcome(RouterOutcome newOutcome) {
        return new RouterResult(fragments, router, newOutcome, metadata);
    }

    public RouterResult withRouter(Router newRouter) {
        return new RouterResult(fragments, newRouter, outcome, metadata);
    }

    public RouterResult withMetadata(String key, Object value) {
        Map<String, Object> next = new LinkedHashMap<>(metadata);
        next.put(key, value);
        return new RouterResult(fragments, router, outcome, next);
    }

    public static RouterResult merge(RouterResult... results) {
        List<SpaceFragment> mergedFragments = new ArrayList<>();
        Map<String, Object> mergedMetadata = new LinkedHashMap<>();
        RouterOutcome merged = RouterOutcome.SUCCESS;
        for (RouterResult result : results) {
            if (result == null) {
                continue;
            }
            mergedFragments.addAll(result.fragments());
            mergedMetadata.putAll(result.metadata());
            merged = mergeOutcome(merged, result.outcome());
        }
        return new RouterResult(mergedFragments, SpaceRouter.direct(), merged, mergedMetadata);
    }

    private static RouterOutcome mergeOutcome(RouterOutcome left, RouterOutcome right) {
        if (left == RouterOutcome.ABORTED || right == RouterOutcome.ABORTED) {
            return RouterOutcome.ABORTED;
        }
        if (left == RouterOutcome.FAILED || right == RouterOutcome.FAILED) {
            return RouterOutcome.FAILED;
        }
        if (left == RouterOutcome.FALLBACK || right == RouterOutcome.FALLBACK) {
            return RouterOutcome.FALLBACK;
        }
        if (left == RouterOutcome.PENDING || right == RouterOutcome.PENDING) {
            return RouterOutcome.PENDING;
        }
        if (left == RouterOutcome.PARTIAL || right == RouterOutcome.PARTIAL) {
            return RouterOutcome.PARTIAL;
        }
        return RouterOutcome.SUCCESS;
    }
}
