package com.prism.core.component.indexer;

import com.prism.core.spi.NumericIndex;
import com.prism.sdk.spi.SpaceComponent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 基于 TreeMap 的有序数值索引，提供 B+树式的范围语义（抽象实现，不暴露具体节点结构）。
 */
public class BPlusNumericIndex<V> implements NumericIndex<V>, SpaceComponent {

    @Override
    public String code() {
        return "bplus-numeric";
    }

    private final TreeMap<Double, List<V>> tree = new TreeMap<>();

    @Override
    public synchronized void put(Number key, V value) {
        if (key == null) {
            return;
        }
        tree.computeIfAbsent(key.doubleValue(), k -> new ArrayList<>()).add(value);
    }

    @Override
    public synchronized List<V> get(Number key) {
        if (key == null) {
            return List.of();
        }
        List<V> values = tree.get(key.doubleValue());
        return values == null ? List.of() : List.copyOf(values);
    }

    @Override
    public synchronized List<V> range(Number from, Number to) {
        double lo = from == null ? Double.NEGATIVE_INFINITY : from.doubleValue();
        double hi = to == null ? Double.POSITIVE_INFINITY : to.doubleValue();
        if (lo > hi) {
            return List.of();
        }
        List<V> result = new ArrayList<>();
        for (Map.Entry<Double, List<V>> entry : tree.subMap(lo, true, hi, true).entrySet()) {
            result.addAll(entry.getValue());
        }
        return List.copyOf(result);
    }

    @Override
    public synchronized void remove(Number key) {
        if (key != null) {
            tree.remove(key.doubleValue());
        }
    }

    @Override
    public synchronized int size() {
        return tree.size();
    }

    @Override
    public synchronized Map<Number, List<V>> snapshot() {
        Map<Number, List<V>> copy = new LinkedHashMap<>();
        for (Map.Entry<Double, List<V>> entry : tree.entrySet()) {
            copy.put(entry.getKey(), Collections.unmodifiableList(new ArrayList<>(entry.getValue())));
        }
        return Collections.unmodifiableMap(copy);
    }
}
