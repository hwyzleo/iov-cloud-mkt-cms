package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 社区信息流游标信封内容。
 * <p>
 * MKT-CMS-DSN-CR-007 §20.3 / D-022-3：CMS 只关心信封内的 {@code releaseId} 与
 * {@code componentId} 绑定关系；{@code innerCursor} 为社区侧不透明游标，原样透传、不解析。
 *
 * @author hwyz_leo
 */
@Getter
@AllArgsConstructor
public class ExploreCommunityCursor {

    private final String releaseId;

    private final String componentId;

    /**
     * 社区侧不透明游标（首页为空）
     */
    private final String innerCursor;
}
