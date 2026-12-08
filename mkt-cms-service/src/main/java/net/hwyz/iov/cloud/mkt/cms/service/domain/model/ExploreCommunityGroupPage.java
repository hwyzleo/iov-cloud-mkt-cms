package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 社区群组页码分页结果（社区侧 offset 分页透传）。
 * <p>
 * MKT-CMS-DSN-CR-007 §20.3 / D-022-4：群组量级小、排序稳定，沿用社区侧 offset 分页，
 * 返回 {@code total / page / size}，不引入游标状态。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExploreCommunityGroupPage {

    private List<ExploreCommunityGroup> items;

    private long total;

    private int page;

    private int size;
}
