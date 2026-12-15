package com.prism.sdk.spi;

import com.prism.sdk.model.SpaceFragment;

import java.util.List;

/** 片段集合与字节互转，保留 meta 身份与治理字段。 */
public interface FragmentCodec {

    byte[] encode(List<SpaceFragment> fragments);

    List<SpaceFragment> decode(byte[] bytes);
}
