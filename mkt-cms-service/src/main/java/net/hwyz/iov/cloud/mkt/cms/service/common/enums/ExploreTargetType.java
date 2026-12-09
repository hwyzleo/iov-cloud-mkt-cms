package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;

/**
 * 探索页跳转目标类型（判别联合）。
 * <p>
 * MKT-CMS-DSN-CR-006 §19.3 / D-012：
 * ARTICLE 必须有 articleId + revisionId；CARD 必须有 cardId + revisionId；
 * H5 必须是白名单 origin 的绝对 HTTPS URL；NATIVE 必须使用元数据下发的 routeCode 与受控参数。
 * MKT-CMS-DSN-CR-007 §20.2 / D-022-5：新增 {@link #POST} / {@link #GROUP}，二者是
 * <b>只读生成类型</b>——仅由服务端读取社区内容时生成，管理端不得提交，且不携带修订标识。
 *
 * @author hwyz_leo
 */
public enum ExploreTargetType {

    /**
     * 文章详情
     */
    ARTICLE,

    /**
     * 卡片详情
     */
    CARD,

    /**
     * 活动详情（可配置目标；MKT-CMS-DSN-CR-008，refId 承载 activityId）
     */
    ACTIVITY,

    /**
     * 白名单 H5 页面
     */
    H5,

    /**
     * 原生页面
     */
    NATIVE,

    /**
     * 社区帖子详情（只读生成，refId 承载 postId）
     */
    POST,

    /**
     * 社区群组详情（只读生成，refId 承载 groupId）
     */
    GROUP;

    /**
     * 是否为社区只读生成的目标类型（管理端不可提交）
     *
     * @return true 表示只读生成类型
     */
    public boolean readOnlyGenerated() {
        return this == POST || this == GROUP;
    }

    /**
     * 解析目标类型
     *
     * @param value 目标类型字符串
     * @return 目标类型
     */
    public static ExploreTargetType parse(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "跳转目标类型不能为空");
        }
        for (ExploreTargetType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "不支持的跳转目标类型: " + value);
    }
}
