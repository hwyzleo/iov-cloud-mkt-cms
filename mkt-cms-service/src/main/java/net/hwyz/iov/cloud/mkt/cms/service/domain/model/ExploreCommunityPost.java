package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * 社区信息流条目（探索页运行时读取视图，不落库）。
 * <p>
 * MKT-CMS-DSN-CR-007 §20.3 / D-022-2：社区组件零条目，内容在读取时实时获取；
 * 本条目不写入 {@code cms_explore_page_item}，也不写入任何展示快照。
 * 图片仅有 URL 与顺序，宽度/高度/MIME/大小为空，不编造元数据。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ExploreCommunityPost {

    private String postId;

    private String userId;

    /**
     * 作者昵称（社区侧可空，缺失为 null，不回退 userId）
     */
    private String authorName;

    /**
     * 作者头像（社区侧可空，缺失为 null）
     */
    private String authorAvatarUrl;

    private String content;

    /**
     * 图片（仅 url 有值，其余元数据为 null；社区侧已按九宫格口径截断）
     */
    private List<ExploreImage> images;

    private List<String> topics;

    /**
     * 话题引用（原样透传，MKT-CMS-DSN-CR-012 §26.2）
     */
    private List<ExploreTopicRef> topicRefs;

    /**
     * 所属群组标识；空串表示全局帖子
     */
    private String groupId;

    /**
     * 地点（可空；未定位为 {@code null}，MKT-COMM-DSN-CR-011）
     */
    private ExplorePostLocation location;

    private long viewCount;

    private long likeCount;

    private long commentCount;

    private Instant createdAt;
}
