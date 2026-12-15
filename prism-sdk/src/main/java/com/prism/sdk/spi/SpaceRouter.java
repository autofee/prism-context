package com.prism.sdk.spi;

/** 空间路由标记：只表达空间级路径意图，不承载 outcome。 */
public interface SpaceRouter extends Router {

    SpaceRouter DIRECT = new Simple("DIRECT");
    SpaceRouter NONE = new Simple("NONE");
    SpaceRouter ALL = new Simple("ALL");

    static SpaceRouter direct() {
        return DIRECT;
    }

    static SpaceRouter none() {
        return NONE;
    }

    static SpaceRouter all() {
        return ALL;
    }

    /** SDK 内置的最小不可变实现，不承载路径结构。 */
    record Simple(String name) implements SpaceRouter {
    }
}
