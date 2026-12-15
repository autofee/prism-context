package com.prism.core.spi;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 数值索引抽象：支持精确查找与范围查找。
 *
 * <p>具体结构（B+树、跳表、有序数组等）由实现决定，本接口只约定行为。</p>
 */
public interface NumericIndex<V> {

    /** 插入或更新一个数值键。 */
    void put(Number key, V value);

    /** 精确查找；无命中返回空列表。 */
    List<V> get(Number key);

    /** 闭区间范围查找 [from, to]；端点为 null 表示无界。 */
    List<V> range(Number from, Number to);

    /** 删除一个键下的全部值。 */
    void remove(Number key);

    /** 当前索引条目数（按 key 计）。 */
    int size();

    /** 导出快照，便于观测或持久化。 */
    Map<Number, List<V>> snapshot();
}
