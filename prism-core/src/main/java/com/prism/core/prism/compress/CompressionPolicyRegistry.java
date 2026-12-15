package com.prism.core.prism.compress;

import com.prism.sdk.model.CompressionAction;
import com.prism.sdk.model.CompressionContext;
import com.prism.sdk.spi.HeatCompressionPolicy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.ServiceLoader;

/**
 * 冷热策略注册表：按 order 排序、code 去重，逐个询问直至得到非 HOLD 决策。
 * 与 TagMapPluginRegistry 一致，通过 ServiceLoader 加载 SPI 实现。
 */
public class CompressionPolicyRegistry {

    private final List<HeatCompressionPolicy> policies = new ArrayList<>();

    public CompressionPolicyRegistry() {
        ServiceLoader.load(HeatCompressionPolicy.class).forEach(this::register);
        if (policies.isEmpty()) {
            register(new DefaultHeatCompressionPolicy());
        }
    }

    public void register(HeatCompressionPolicy policy) {
        if (policy == null) {
            return;
        }
        if (policies.stream().anyMatch(p -> p.code().equals(policy.code()))) {
            return;
        }
        policies.add(policy);
        policies.sort(Comparator.comparingInt(HeatCompressionPolicy::order));
    }

    public List<HeatCompressionPolicy> policies() {
        return List.copyOf(policies);
    }

    /**
     * 合并决策：按 order 取第一个非 HOLD 且 supports 当前状态的策略。
     * 硬否决（子树热 / in-flight）由调用方在此方法之前执行，不经过本注册表。
     */
    public CompressionAction decide(CompressionContext ctx) {
        for (HeatCompressionPolicy policy : policies) {
            if (!policy.supports(ctx.status())) {
                continue;
            }
            CompressionAction action = policy.decide(ctx);
            if (action != null && action != CompressionAction.HOLD) {
                return action;
            }
        }
        return CompressionAction.HOLD;
    }
}
