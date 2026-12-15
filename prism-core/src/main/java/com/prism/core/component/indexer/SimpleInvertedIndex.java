package com.prism.core.component.indexer;

import com.prism.core.spi.InvertedIndex;
import com.prism.sdk.spi.SpaceComponent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 分词倒排索引：词项 → 文档集合，分词器可替换。 */
public class SimpleInvertedIndex implements InvertedIndex, SpaceComponent {

    @Override
    public String code() {
        return "simple-inverted";
    }

    private final Tokenizer tokenizer;
    private final Map<String, Set<String>> postings = new LinkedHashMap<>();
    private final Map<String, List<String>> documents = new HashMap<>();

    public SimpleInvertedIndex() {
        this(SimpleInvertedIndex::defaultTokenize);
    }

    public SimpleInvertedIndex(Tokenizer tokenizer) {
        this.tokenizer = tokenizer == null ? SimpleInvertedIndex::defaultTokenize : tokenizer;
    }

    @Override
    public synchronized void put(String docId, String text) {
        if (docId == null) {
            return;
        }
        remove(docId);
        List<String> terms = tokenizer.tokenize(text == null ? "" : text);
        documents.put(docId, terms);
        for (String term : terms) {
            postings.computeIfAbsent(term, k -> new LinkedHashSet<>()).add(docId);
        }
    }

    @Override
    public synchronized Set<String> search(String term) {
        if (term == null) {
            return Set.of();
        }
        Set<String> docs = postings.get(term);
        return docs == null ? Set.of() : Set.copyOf(docs);
    }

    @Override
    public synchronized Set<String> searchAny(Collection<String> terms) {
        Set<String> result = new LinkedHashSet<>();
        if (terms == null) {
            return result;
        }
        for (String term : terms) {
            Set<String> docs = postings.get(term);
            if (docs != null) {
                result.addAll(docs);
            }
        }
        return result;
    }

    @Override
    public synchronized Set<String> searchAll(Collection<String> terms) {
        if (terms == null || terms.isEmpty()) {
            return Set.of();
        }
        Set<String> result = null;
        for (String term : terms) {
            Set<String> docs = postings.get(term);
            if (docs == null || docs.isEmpty()) {
                return Set.of();
            }
            if (result == null) {
                result = new LinkedHashSet<>(docs);
            } else {
                result.retainAll(docs);
            }
        }
        return result == null ? Set.of() : result;
    }

    @Override
    public synchronized void remove(String docId) {
        List<String> terms = documents.remove(docId);
        if (terms == null) {
            return;
        }
        for (String term : terms) {
            Set<String> docs = postings.get(term);
            if (docs != null) {
                docs.remove(docId);
                if (docs.isEmpty()) {
                    postings.remove(term);
                }
            }
        }
    }

    @Override
    public synchronized int size() {
        return documents.size();
    }

    @Override
    public Tokenizer tokenizer() {
        return tokenizer;
    }

    @Override
    public synchronized Map<String, Set<String>> snapshot() {
        Map<String, Set<String>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Set<String>> entry : postings.entrySet()) {
            copy.put(entry.getKey(), Set.copyOf(entry.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }

    private static List<String> defaultTokenize(String text) {
        List<String> terms = new ArrayList<>();
        for (String part : text.toLowerCase().split("[\\s,，。;；、/|]+")) {
            if (!part.isBlank()) {
                terms.add(part);
            }
        }
        return terms;
    }
}
