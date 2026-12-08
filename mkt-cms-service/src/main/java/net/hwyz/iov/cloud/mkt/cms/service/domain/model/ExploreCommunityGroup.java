package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 社区群组条目（探索页运行时读取视图，不落库）。
 * <p>
 * MKT-CMS-DSN-CR-007 §20.3 / D-022-2：仅返回正常状态且非私密群组；
 * 本条目不写入 {@code cms_explore_page_item}，也不写入任何展示快照。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ExploreCommunityGroup {

    private String groupId;

    private String name;

    /**
     * 群组类型：CAR_FRIEND 车友群 / INTEREST 兴趣圈
     */
    private String groupType;

    private String avatar;

    private String description;

    private int memberCount;

    private String vehicleSeriesId;

    private String vehicleSeriesName;
}
