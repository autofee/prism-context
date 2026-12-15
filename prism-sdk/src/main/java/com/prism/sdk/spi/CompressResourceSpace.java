package com.prism.sdk.spi;

import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;

/**
 * 压缩资源空间：拥有 compresser。
 *
 * <p>它建立的是 ResourceSpace → Compresser → IndexSpace 之间的桥梁：
 * 资源片段先被压缩为适合索引的片段，再由 IndexSpace.indexer() 生成索引片段。</p>
 */
public interface CompressResourceSpace extends ResourceSpace {

    Compresser compresser();

    @Override
    default RouterResult push(SpaceFragment fragment) {
        Compresser compresser = compresser();
        if (compresser == null) {
            return RouterResult.none(fragment);
        }

        SpaceFragment compressed = compresser.compress(fragment);
        if (compressed == null) {
            return RouterResult.none(fragment);
        }

        return push(SpaceRouter.direct(), compressed);
    }
}
