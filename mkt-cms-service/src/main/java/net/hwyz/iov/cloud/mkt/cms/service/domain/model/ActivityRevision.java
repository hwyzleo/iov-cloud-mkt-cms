package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;

import java.time.Instant;
import java.util.List;

/**
 * 活动不可变修订。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.2 / D-023：草稿可改、发布后不可改删；
 * cover 恒等于有序图集首图，contentHash 覆盖标题/摘要/地区/时间/开关/正文/图集。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ActivityRevision {

    private Long id;

    private String revisionId;

    private String activityId;

    private int revisionNo;

    private String title;

    /**
     * 可选摘要（列表副标题，≤200）；为空表示未填写
     */
    private String summary;

    private String regionText;

    private Instant startAt;

    private Instant endAt;

    private boolean commentable;

    private boolean likeable;

    private String contentType;

    private String body;

    private String contentHash;

    private ExploreRevisionStatus revisionStatus;

    private String requestId;

    private String requestHash;

    private String expectedCurrentRevisionId;

    private String publishedBy;

    private Instant publishedAt;

    private String createBy;

    private Instant createTime;

    private String modifyBy;

    private Instant modifyTime;

    /**
     * 有序图集（首图为封面），不持久化在修订行，由应用层装配
     */
    private List<ActivityImage> images;

    /**
     * 封面图（= images[0]；空图集为空）
     *
     * @return 封面
     */
    public ActivityImage cover() {
        return images == null || images.isEmpty() ? null : images.get(0);
    }

    /**
     * 草稿内容原地更新（保留修订标识、序号与创建信息）
     *
     * @param title       标题
     * @param summary     摘要（可空）
     * @param regionText  地区
     * @param startAt     开始时间
     * @param endAt       结束时间
     * @param commentable 是否允许评论
     * @param likeable    是否允许点赞
     * @param contentType 正文格式
     * @param body        安全 HTML 正文
     * @param contentHash 内容哈希
     * @param images      有序图集
     * @param operator    操作人
     * @param now         服务端时间
     * @return 更新后的草稿修订
     */
    public ActivityRevision revised(String title, String summary, String regionText,
                                    Instant startAt, Instant endAt, boolean commentable, boolean likeable,
                                    String contentType, String body, String contentHash,
                                    List<ActivityImage> images, String operator, Instant now) {
        return toBuilder()
                .title(title)
                .summary(summary)
                .regionText(regionText)
                .startAt(startAt)
                .endAt(endAt)
                .commentable(commentable)
                .likeable(likeable)
                .contentType(contentType)
                .body(body)
                .contentHash(contentHash)
                .images(images)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
    }

    /**
     * 草稿定稿为不可变已发布修订
     *
     * @param requestId                 幂等请求标识
     * @param requestHash               规范命令哈希
     * @param expectedCurrentRevisionId 发布前提
     * @param operator                  操作人
     * @param now                       服务端时间
     * @return 已发布修订
     */
    public ActivityRevision published(String requestId, String requestHash,
                                      String expectedCurrentRevisionId, String operator, Instant now) {
        return toBuilder()
                .revisionStatus(ExploreRevisionStatus.PUBLISHED)
                .requestId(requestId)
                .requestHash(requestHash)
                .expectedCurrentRevisionId(expectedCurrentRevisionId)
                .publishedBy(operator)
                .publishedAt(now)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
    }
}
