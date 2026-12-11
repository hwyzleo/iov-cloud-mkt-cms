package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * 聚合搜索「用户」域条目。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.2：仅 {@code userId / nickname / avatarUrl}，
 * 不返回手机号、邮箱、真实姓名等敏感个人信息（由 sec-ciam 保证）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ExploreSearchUserItem {

    private final String userId;

    private final String nickname;

    private final String avatarUrl;
}
