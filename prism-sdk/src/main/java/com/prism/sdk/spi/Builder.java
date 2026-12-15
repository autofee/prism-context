package com.prism.sdk.spi;

import com.prism.sdk.model.SpaceFragment;

import java.util.List;

/** 构建能力：把源片段构建为结构化片段。 */
public interface Builder extends SpaceComponent {

    @Override
    default String code() {
        return getClass().getSimpleName();
    }

    /** 可插拔构建步骤；默认无步骤。 */
    default List<BuildStep> steps() {
        return List.of();
    }

    /** 使用 BuildStep 链构建；null 表示当前步骤跳过。 */
    default SpaceFragment build(SpaceFragment source) {
        List<BuildStep> steps = steps();
        if (steps == null || steps.isEmpty()) {
            return source;
        }

        SpaceFragment current = source;
        SpaceFragment previous = null;
        for (BuildStep step : steps) {
            if (step == null) {
                continue;
            }
            SpaceFragment next = step.apply(current, previous);
            if (next == null) {
                continue;
            }
            previous = current;
            current = next;
        }
        return current;
    }
}
