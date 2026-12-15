package com.prism.core.prism;

import com.prism.core.model.Fragments;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.ContextPrism;
import com.prism.sdk.spi.ContextSpace;
import com.prism.sdk.spi.ExtractSpace;
import com.prism.sdk.spi.IndexSpace;
import com.prism.sdk.spi.PrismRouter;
import com.prism.sdk.spi.ResourceSpace;
import com.prism.sdk.spi.SpaceRouter;
import com.prism.sdk.spi.TraceSpace;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 基本棱镜：顶层 append 把片段送给默认空间与各能力空间，pull 汇总结果。
 *
 * <p>不含消化策略；挂载能力空间由 attachSpace 完成。</p>
 */
public class BasicPrism implements ContextPrism {

    private final String code;
    private final Set<String> interests;
    private final ContextSpace defaultSpace;
    private final List<ContextSpace> attached = new ArrayList<>();

    public BasicPrism(String code, ContextSpace defaultSpace) {
        this(code, defaultSpace, Set.of());
    }

    public BasicPrism(String code, ContextSpace defaultSpace, Set<String> interests) {
        this.code = Objects.requireNonNull(code, "code");
        this.defaultSpace = Objects.requireNonNull(defaultSpace, "defaultSpace");
        this.interests = interests == null ? Set.of() : Set.copyOf(interests);
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public Set<String> interests() {
        return interests;
    }

    public ContextSpace defaultSpace() {
        return defaultSpace;
    }

    public List<ContextSpace> attachedSpaces() {
        return List.copyOf(attached);
    }

    public BasicPrism attach(ContextSpace space) {
        if (space != null && !attached.contains(space)) {
            attached.add(space);
        }
        return this;
    }

    @Override
    public RouterResult append(PrismRouter router, SpaceFragment fragment) {
        if (fragment == null || !supports(fragment)) {
            return RouterResult.none(fragment);
        }
        List<RouterResult> results = new ArrayList<>();
        results.add(defaultSpace.push(fragment));
        for (ContextSpace space : attached) {
            results.add(space.push(fragment));
        }
        return RouterResult.merge(results.toArray(new RouterResult[0]));
    }

    @Override
    public RouterResult pull(PrismRouter router) {
        List<RouterResult> results = new ArrayList<>();
        results.add(defaultSpace.pull(SpaceRouter.all()));
        for (ContextSpace space : attached) {
            results.add(space.pull(SpaceRouter.all()));
        }
        return RouterResult.merge(results.toArray(new RouterResult[0]));
    }

    @Override
    public RouterResult attachSpace(PrismRouter router, ResourceSpace space) {
        return attachAndOk(space);
    }

    @Override
    public RouterResult attachSpace(PrismRouter router, IndexSpace space) {
        return attachAndOk(space);
    }

    @Override
    public RouterResult attachSpace(PrismRouter router, TraceSpace space) {
        return attachAndOk(space);
    }

    @Override
    public RouterResult attachSpace(PrismRouter router, ExtractSpace space) {
        return attachAndOk(space);
    }

    private RouterResult attachAndOk(ContextSpace space) {
        if (space == null) {
            return RouterResult.failed("attach null space");
        }
        attach(space);
        return RouterResult.ok(Fragments.of(code(), space.code(), code(), "SPACE", space.code()));
    }
}
