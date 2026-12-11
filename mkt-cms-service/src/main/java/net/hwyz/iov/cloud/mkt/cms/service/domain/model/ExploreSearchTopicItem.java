package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * 聚合搜索「话题」域条目（字段沿用 mkt-comm 搜索契约）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ExploreSearchTopicItem {

    private final String topicId;

    private final String name;

    private final int postCount;
}
