package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;

/**
 * 社区帖子地点（探索页透传，MKT-COMM-DSN-CR-011）。
 * <p>
 * 未定位时为 {@code null}；CMS 只做原样透传，不解析、不补全、不转换坐标系。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ExplorePostLocation {

    private final String poiId;

    private final String name;

    private final String address;

    private final BigDecimal longitude;

    private final BigDecimal latitude;

    private final String coordType;
}
