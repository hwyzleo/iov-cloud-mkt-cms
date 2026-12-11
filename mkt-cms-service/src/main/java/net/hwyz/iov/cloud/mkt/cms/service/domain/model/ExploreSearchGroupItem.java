package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * 聚合搜索「群组」域条目（字段沿用 mkt-comm 搜索契约）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ExploreSearchGroupItem {

    private final String groupId;

    private final String name;

    private final String groupType;

    private final String avatar;

    private final String description;

    private final long memberCount;

    private final String vehicleSeriesId;

    private final String vehicleSeriesName;
}
