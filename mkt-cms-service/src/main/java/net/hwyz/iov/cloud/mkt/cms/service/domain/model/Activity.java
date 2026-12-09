package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;

import java.time.Instant;

/**
 * 活动根实体。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.2 / D-023：根实体只保留稳定标识、双修订指针与乐观锁；
 * 内容由不可变修订承载。根状态只有 PUBLISHED / OFFLINE，展示状态由服务端时间推导。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class Activity {

    private Long id;

    private String activityId;

    private ExploreContentStatus status;

    /**
     * 当前唯一可编辑草稿修订；为空表示没有草稿
     */
    private String draftRevisionId;

    /**
     * 当前已发布修订；手机端与卡片目标只读取此指针
     */
    private String currentRevisionId;

    private int lockVersion;

    private String createBy;

    private Instant createTime;

    private String modifyBy;

    private Instant modifyTime;

    /**
     * 是否已发布（存在当前发布修订）
     *
     * @return 是否已发布
     */
    public boolean published() {
        return status == ExploreContentStatus.PUBLISHED && currentRevisionId != null;
    }

    /**
     * 是否可互动（已发布且未下线）；时间窗不参与判断
     *
     * @return 是否可互动
     */
    public boolean interactable() {
        return published();
    }

    /**
     * 绑定/更新可编辑草稿指针（递增根乐观锁）
     *
     * @param draftRevisionId 草稿修订标识
     * @param operator        操作人
     * @param now             服务端时间
     * @return 更新后的根实体
     */
    public Activity drafted(String draftRevisionId, String operator, Instant now) {
        return toBuilder()
                .draftRevisionId(draftRevisionId)
                .lockVersion(lockVersion + 1)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
    }

    /**
     * 切换当前发布指针并清空草稿
     *
     * @param revisionId 新当前修订标识
     * @param operator   操作人
     * @param now        服务端时间
     * @return 更新后的根实体
     */
    public Activity published(String revisionId, String operator, Instant now) {
        return toBuilder()
                .status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId(revisionId)
                .draftRevisionId(null)
                .lockVersion(lockVersion + 1)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
    }

    /**
     * 立即下线（历史修订与草稿保留，不回退旧版本）
     *
     * @param operator 操作人
     * @param now      服务端时间
     * @return 更新后的根实体
     */
    public Activity offline(String operator, Instant now) {
        return toBuilder()
                .status(ExploreContentStatus.OFFLINE)
                .lockVersion(lockVersion + 1)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
    }

    /**
     * 展示状态（由服务端时间推导，不落库）
     *
     * @param startAt 开始时间
     * @param endAt   结束时间
     * @param now     服务端当前时间
     * @return 展示状态
     */
    public static ActivityPhase phaseOf(Instant startAt, Instant endAt, Instant now) {
        return ActivityPhase.of(startAt, endAt, now);
    }
}
