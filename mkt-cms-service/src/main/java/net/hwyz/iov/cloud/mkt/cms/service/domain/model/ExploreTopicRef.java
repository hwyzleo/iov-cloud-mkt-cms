package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 帖子话题引用（探索页透传，MKT-CMS-DSN-CR-012 §26.2）。
 * <p>
 * 上游 mkt-comm 契约类型 {@code CommTopicRefResponse} 仅限基础设施适配层使用，
 * 领域层使用本值对象；{@code topicId} 空串与 {@code name} 为 {@code null} 均原样保留，
 * 不过滤、不编造、不改顺序。
 *
 * @author hwyz_leo
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExploreTopicRef {

    /**
     * 话题业务标识（缺失/异常时为空串 {@code ""}）
     */
    private String topicId;

    /**
     * 话题名称（缺失为 {@code null}）
     */
    private String name;
}
