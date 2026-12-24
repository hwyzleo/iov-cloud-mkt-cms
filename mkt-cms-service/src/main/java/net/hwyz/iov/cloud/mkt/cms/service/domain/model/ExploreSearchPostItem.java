package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.List;

/**
 * 聚合搜索「帖子」域条目（字段沿用 mkt-comm 搜索契约）。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.2：聚合层只做字段映射与降级归一，
 * 不二次补全作者昵称/头像（mkt-comm 已在服务端批量装配），也不返回个性化互动状态。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ExploreSearchPostItem {

    private final String postId;

    private final String userId;

    private final String authorName;

    private final String authorAvatarUrl;

    private final String content;

    /**
     * 图片 URL 列表（沿用 mkt-comm 契约，仅 URL，无宽高/大小元数据）
     */
    private final List<String> images;

    private final List<String> topics;

    /**
     * 话题引用（原样透传，MKT-CMS-DSN-CR-012 §26.2）
     */
    private final List<ExploreTopicRef> topicRefs;

    private final String groupId;

    /**
     * 地点（可空；未定位为 {@code null}，MKT-COMM-DSN-CR-011）
     */
    private final ExplorePostLocation location;

    private final long viewCount;

    private final long likeCount;

    private final long commentCount;

    private final Instant createdAt;
}
