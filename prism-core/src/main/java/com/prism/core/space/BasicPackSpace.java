package com.prism.core.space;

import com.prism.sdk.spi.ContextSpace;

/** 可直接使用的组合空间：以给定主空间承载数据，组件子空间可动态挂载/卸载。 */
public class BasicPackSpace extends AbstractPackSpace<BasicPackSpace> {

    public BasicPackSpace(String code, ContextSpace mainSpace) {
        super(code, mainSpace);
    }
}
