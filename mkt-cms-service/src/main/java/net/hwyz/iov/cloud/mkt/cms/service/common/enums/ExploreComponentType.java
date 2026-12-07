package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;

/**
 * 探索页组件类型。
 * <p>
 * MKT-CMS-DSN-CR-006 §19.3 / D-021：内容类型与展示样式解耦，卡片统一使用 {@link #CARD_GRID}，
 * 具体展示形态由组件样式（CAROUSEL / ADAPTIVE_GRID / HORIZONTAL_SCROLL / IMAGE_TEXT_LIST）决定；
 * 原 BANNER_CAROUSEL / TOPIC_GRID 组件类型已废弃。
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
    ARTICLE_FEED;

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
