package net.hwyz.iov.cloud.mkt.cms.service.domain.port;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCountsResult;

import java.util.Collection;

/**
 * 活动互动计数只读端口（mkt-comm 通用互动子域）。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.6 / D-027：CMS 不落互动数据，只批量读取计数；
 * 任何失败返回不可用标记，由应用层降级为 null，不阻断页面。
 *
 * @author hwyz_leo
 */
public interface ActivityInteractionGateway {

    /**
     * 批量读取活动互动计数
     *
     * @param activityIds 活动标识集合（去重保序）
     * @return 计数结果（含可用性标记）
     */
    ActivityInteractionCountsResult counts(Collection<String> activityIds);
}
