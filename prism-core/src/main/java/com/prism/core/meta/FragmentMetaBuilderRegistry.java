package com.prism.core.meta;

import com.prism.sdk.spi.FragmentMetaBuilder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.ServiceLoader;

/**
 * 构建器注册表：ServiceLoader 加载自定义实现，按 order 排序、code 去重。
 *
 * <p>默认顺序：sequential → hash → uuid；外部实现可用更小 order 抢占首选。</p>
 */
public class FragmentMetaBuilderRegistry {

    private final List<FragmentMetaBuilder> builders = new ArrayList<>();

    public FragmentMetaBuilderRegistry() {
        ServiceLoader.load(FragmentMetaBuilder.class).forEach(this::register);
        register(new SequentialMetaBuilder());
        register(new HashMetaBuilder());
        register(new UuidMetaBuilder());
    }

    public void register(FragmentMetaBuilder builder) {
        if (builder == null) {
            return;
        }
        if (builders.stream().anyMatch(b -> b.code().equals(builder.code()))) {
            return;
        }
        builders.add(builder);
        builders.sort(Comparator.comparingInt(FragmentMetaBuilder::order));
    }

    public List<FragmentMetaBuilder> builders() {
        return List.copyOf(builders);
    }

    public FragmentMetaBuilder first() {
        return builders.isEmpty() ? new SequentialMetaBuilder() : builders.get(0);
    }

    public FragmentMetaBuilder byCode(String code) {
        return builders.stream()
                .filter(b -> b.code().equals(code))
                .findFirst()
                .orElseGet(this::first);
    }
}
