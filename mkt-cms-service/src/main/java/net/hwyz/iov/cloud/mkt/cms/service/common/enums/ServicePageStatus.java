package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

/**
 * 服务页页面版本状态。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.2 / D-032：版本 0 为唯一草稿；版本 &gt; 0 为不可变发布版本，
 * 状态包含待生效（SCHEDULED）、已生效（PUBLISHED）、已下线（OFFLINE）、
 * 已到期（EXPIRED）与已取消（CANCELED，取消定时发布）。
 *
 * @author hwyz_leo
 */
public enum ServicePageStatus {

    /**
     * 草稿（page_version=0，唯一）
     */
    DRAFT,

    /**
     * 待生效（定时发布）
     */
    SCHEDULED,

    /**
     * 已生效（当前或历史发布版本）
     */
    PUBLISHED,

    /**
     * 已到期（调度清除当前指针，不自动回退旧版本）
     */
    EXPIRED,

    /**
     * 已下线
     */
    OFFLINE,

    /**
     * 定时发布已取消
     */
    CANCELED
}
