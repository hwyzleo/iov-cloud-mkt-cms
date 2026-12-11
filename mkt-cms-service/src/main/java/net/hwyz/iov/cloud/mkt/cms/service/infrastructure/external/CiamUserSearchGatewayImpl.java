package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.external;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.framework.common.bean.PageResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchUserItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreUserSearchGateway;
import net.hwyz.iov.cloud.sec.ciam.api.service.CiamUserService;
import net.hwyz.iov.cloud.sec.ciam.api.vo.UserSearchItem;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户聚合搜索网关实现（sec-ciam {@link CiamUserService} Feign 适配）。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.3 / D-031-2：
 * <ul>
 *   <li>CIAM 分页从 <b>1</b> 开始，手机契约从 <b>0</b> 开始，调用时 {@code page + 1}，响应回显 CMS 页码；</li>
 *   <li>{@code CiamUserServiceFallbackFactory} 以降级返回 {@code null} 表达不可用，
 *       与 Feign 直抛异常一并归一为 {@code null}（AC-133）；</li>
 *   <li>脏条目（缺少 {@code userId}）跳过并 WARN；不返回任何敏感个人信息。</li>
 * </ul>
 *
 * @author hwyz_leo
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CiamUserSearchGatewayImpl implements ExploreUserSearchGateway {

    private final CiamUserService ciamUserService;

    @Override
    public ExploreSearchPage<ExploreSearchUserItem> search(String keyword, int page, int size) {
        PageResult<UserSearchItem> response;
        try {
            response = ciamUserService.searchUsersByNickname(keyword, page + 1, size);
        } catch (RuntimeException exception) {
            // 关键词属用户输入，日志不回显原文（O-028）
            log.warn("用户聚合搜索失败，按不可用降级: page={}, size={}, cause={}",
                    page, size, exception.getMessage());
            return null;
        }
        if (response == null) {
            log.warn("用户聚合搜索返回不可用（降级）: page={}, size={}", page, size);
            return null;
        }
        List<ExploreSearchUserItem> items = new ArrayList<>();
        if (response.getItems() != null) {
            for (UserSearchItem item : response.getItems()) {
                if (item == null || !StringUtils.hasText(item.getUserId())) {
                    log.warn("用户聚合搜索条目缺少 userId，已跳过");
                    continue;
                }
                items.add(ExploreSearchUserItem.builder()
                        .userId(item.getUserId())
                        .nickname(text(item.getNickname()))
                        .avatarUrl(text(item.getAvatarUrl()))
                        .build());
            }
        }
        return ExploreSearchPage.of(items, response.getTotal(), page, size);
    }

    private String text(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
