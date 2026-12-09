package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;

import java.time.Instant;

/**
 * 活动管理检索条件（下推到数据库，禁止内存过滤与分页）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ActivitySearchCriteria {

    /**
     * 标题/摘要/地区模糊关键词
     */
    private String keyword;

    /**
     * 地区模糊关键词
     */
    private String region;

    /**
     * 根状态：PUBLISHED / OFFLINE
     */
    private String status;

    /**
     * 展示状态筛选（由时间推导，SQL 条件表达）
     */
    private ActivityPhase phase;

    /**
     * 开始时间下界（活动开始时间 >= 该值）
     */
    private Instant startFrom;

    /**
     * 开始时间上界（活动开始时间 <= 该值）
     */
    private Instant startTo;
}
