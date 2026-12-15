package com.prism.sdk.spi;

import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;

/** 索引空间：拥有 indexer，可基于源片段执行 reindex。 */
public interface IndexSpace extends ContextSpace {

    Indexer indexer();

    default RouterResult reindex(SpaceFragment source) {
        Indexer indexer = indexer();
        if (indexer == null) {
            return RouterResult.none(source);
        }

        SpaceFragment indexed = indexer.reindex(source);
        if (indexed == null) {
            return RouterResult.none(source);
        }

        return push(SpaceRouter.direct(), indexed);
    }
}
