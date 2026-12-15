package com.prism.sdk.spi;

/** 棱镜路由标记：表达棱镜级编排路径，不承载 outcome。 */
public interface PrismRouter extends Router {

    PrismRouter DIRECT = new Simple("DIRECT");
    PrismRouter NONE = new Simple("NONE");
    PrismRouter ALL = new Simple("ALL");

    static PrismRouter direct() {
        return DIRECT;
    }

    static PrismRouter none() {
        return NONE;
    }

    static PrismRouter all() {
        return ALL;
    }

    record Simple(String name) implements PrismRouter {
    }
}
