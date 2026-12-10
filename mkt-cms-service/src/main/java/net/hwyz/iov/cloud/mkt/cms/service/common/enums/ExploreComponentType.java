package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;

/**
 * 探索页组件类型。
 * <p>
 * MKT-CMS-DSN-CR-006 §19.3 / D-021：内容类型与展示样式解耦，卡片统一使用 {@link #CARD_GRID}，
 * 具体展示形态由组件样式（CAROUSEL / ADAPTIVE_GRID / HORIZONTAL_SCROLL / IMAGE_TEXT_LIST）决定；
 * 原 BANNER_CAROUSEL / TOPIC_GRID 组件类型已废弃。
 * MKT-CMS-DSN-CR-007 §20.2 / D-022-2：新增 {@link #COMMUNITY_FEED} / {@link #COMMUNITY_GROUP}
 * 两类社区动态组件，零条目、读取时实时拉取社区只读服务，不物化、不落库。
 * MKT-CMS-DSN-CR-009 §22.2 / D-028-2：新增 {@link #ACTIVITY_FEED} 活动列表动态组件，
 * 零条目、读取时实时查询 CMS 自身活动列表，页面只固定组件存在性、类型、受控配置与排序。
 *
 * @author hwyz_leo
 */
public enum ExploreComponentType {

    /**
     * 卡片组件（轮播 / 自适应网格 / 横向滑动 / 左图右文由 style 决定）
     */
    CARD_GRID,

    /**
     * 文章信息流
     */
    ARTICLE_FEED,

    /**
     * 社区信息流（mkt-comm 实时数据源，零条目）
     */
    COMMUNITY_FEED,

    /**
     * 社区群组（mkt-comm 实时数据源，零条目）
     */
    COMMUNITY_GROUP,

    /**
     * 活动列表（CMS 自身活动子域实时数据源，零条目）
     */
    ACTIVITY_FEED;

    /**
     * 是否为社区动态组件（零条目、读取时实时拉取）
     *
     * @return true 表示社区组件
     */
    public boolean community() {
        return this == COMMUNITY_FEED || this == COMMUNITY_GROUP;
    }

    /**
     * 是否为活动列表动态组件（零条目、读取时实时查询活动列表）
     *
     * @return true 表示活动列表组件
     */
    public boolean activityFeed() {
        return this == ACTIVITY_FEED;
    }

    /**
     * 零条目组件：不引用任何 CMS 内容修订、不产生条目行与展示快照
     *
     * @return true 表示零条目组件
     */
    public boolean zeroItem() {
        return community() || activityFeed();
    }

    /**
     * 解析组件类型
     *
     * @param value 组件类型字符串
     * @return 组件类型
     */
    public static ExploreComponentType parse(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "组件类型不能为空");
        }
        for (ExploreComponentType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "不支持的组件类型: " + value);
    }
}
