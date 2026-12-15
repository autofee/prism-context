package com.prism.core.spi;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 倒排索引抽象：把文档按词项映射到文档标识集合。
 *
 * <p>分词策略由 {@link #tokenizer()} 提供；具体存储结构由实现决定。</p>
 */
public interface InvertedIndex {

    /** 插入或更新一个文档。 */
    void put(String docId, String text);

    /** 按单个词项查文档标识。 */
    Set<String> search(String term);

    /** 按多个词项取并集。 */
    Set<String> searchAny(Collection<String> terms);

    /** 按多个词项取交集。 */
    Set<String> searchAll(Collection<String> terms);

    /** 删除一个文档。 */
    void remove(String docId);

    /** 当前文档数。 */
    int size();

    /** 分词器，供索引与调用方共用。 */
    Tokenizer tokenizer();

    /** 词项 → 文档标识的快照。 */
    Map<String, Set<String>> snapshot();

    /** 最小分词 SPI。 */
    interface Tokenizer {
        List<String> tokenize(String text);
    }
}
