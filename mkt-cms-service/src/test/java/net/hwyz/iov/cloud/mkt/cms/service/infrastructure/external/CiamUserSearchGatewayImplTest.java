package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.external;

import net.hwyz.iov.cloud.framework.common.bean.PageResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchUserItem;
import net.hwyz.iov.cloud.sec.ciam.api.service.CiamUserService;
import net.hwyz.iov.cloud.sec.ciam.api.vo.UserSearchItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户聚合搜索网关适配测试（MKT-CMS-DSN-CR-011 §25.1.3 / AT-047、AT-048）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("用户聚合搜索网关 - 页码换算、字段映射与降级")
class CiamUserSearchGatewayImplTest {

    @Mock
    private CiamUserService ciamUserService;

    private CiamUserSearchGatewayImpl gateway;

    @BeforeEach
    void setUp() {
        gateway = new CiamUserSearchGatewayImpl(ciamUserService);
    }

    @Test
    @DisplayName("CMS 页码 0 起换算 CIAM 1 起，响应回显 CMS 页码与 hasMore")
    void 页码换算与映射() {
        when(ciamUserService.searchUsersByNickname("星舰", 2, 10))
                .thenReturn(PageResult.<UserSearchItem>builder()
                        .items(List.of(UserSearchItem.builder()
                                .userId("u1").nickname("昵称").avatarUrl("https://assets.example/u1.png")
                                .build()))
                        .total(15L).page(1).size(10)
                        .build());

        ExploreSearchPage<ExploreSearchUserItem> page = gateway.search("星舰", 1, 10);

        verify(ciamUserService).searchUsersByNickname("星舰", 2, 10);
        assertEquals(15L, page.getTotal());
        assertEquals(1, page.getPage());
        assertEquals(10, page.getSize());
        assertTrue(page.isHasMore());
        assertFalse(page.isUnavailable());
        assertEquals("u1", page.getItems().get(0).getUserId());
        assertEquals("昵称", page.getItems().get(0).getNickname());
    }

    @Test
    @DisplayName("CIAM 降级（fallback 返回 null）→ 网关返回 null，由应用层标记用户域不可用")
    void 降级返回null() {
        when(ciamUserService.searchUsersByNickname(anyString(), anyInt(), anyInt())).thenReturn(null);

        assertNull(gateway.search("星舰", 0, 10));
    }

    @Test
    @DisplayName("Feign 直抛异常 → 网关吞掉并返回 null")
    void 异常归一() {
        when(ciamUserService.searchUsersByNickname(anyString(), anyInt(), anyInt()))
                .thenThrow(new IllegalStateException("ciam down"));

        assertNull(gateway.search("星舰", 0, 10));
    }

    @Test
    @DisplayName("脏条目（缺少 userId）跳过，不整块失败")
    void 脏条目跳过() {
        when(ciamUserService.searchUsersByNickname(eq("星舰"), eq(1), eq(10)))
                .thenReturn(PageResult.<UserSearchItem>builder()
                        .items(List.of(UserSearchItem.builder().userId(" ").build(),
                                UserSearchItem.builder().userId("u2").build()))
                        .total(2L).page(0).size(10)
                        .build());

        ExploreSearchPage<ExploreSearchUserItem> page = gateway.search("星舰", 0, 10);

        assertEquals(1, page.getItems().size());
        assertEquals("u2", page.getItems().get(0).getUserId());
    }
}
