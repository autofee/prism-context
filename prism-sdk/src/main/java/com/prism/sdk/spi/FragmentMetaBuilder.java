package com.prism.sdk.spi;

import com.prism.sdk.model.SpaceFragment;

/**
 * 片段元数据构建 SPI：把进入空间的新片段补全为带完整身份证的片段。
 *
 * <p>语义为 fill-if-absent：已有身份字段不得覆盖，否则破坏传播路径的可追溯性。</p>
 * <p>多实现按 {@link #order()} 排序、{@link #code()} 去重，由注册表选择。</p>
 */
public interface FragmentMetaBuilder {

    String code();

    default int order() {
        return 0;
    }

    /** dataId 前缀，供需要前缀定位的空间（如 MapSpace）使用。 */
    default String prefix() {
        return "";
    }

    /**
     * 为目标空间构建片段元数据。
     *
     * @param fragment  进入空间的片段，meta 允许为空或部分缺失
     * @param spaceMeta 目标空间的元数据声明
     * @return 补全后的元数据；返回 null 表示放弃补全（调用方保留原 meta）
     */
    FragmentMeta buildMeta(SpaceFragment fragment, SpaceMeta spaceMeta);
}
