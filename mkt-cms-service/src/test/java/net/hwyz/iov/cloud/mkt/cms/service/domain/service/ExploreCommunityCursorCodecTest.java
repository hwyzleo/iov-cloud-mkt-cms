package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityCursor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 社区信息流游标信封编解码测试（MKT-CMS-DSN-CR-007 §20.3 / AT-034）。
 *
 * @author hwyz_leo
 */
@DisplayName("社区信息流游标 - 往返/绑定/篡改/畸形")
class ExploreCommunityCursorCodecTest {

    private final ExploreCommunityCursorCodec codec = new ExploreCommunityCursorCodec();

    @Test
    @DisplayName("往返保持 releaseId/componentId 与社区侧内层游标")
    void 往返() {
        String token = codec.encode("er_01", "ecp_feed", "inner-token");
        ExploreCommunityCursor cursor = codec.decode(token);
        assertEquals("er_01", cursor.getReleaseId());
        assertEquals("ecp_feed", cursor.getComponentId());
        assertEquals("inner-token", cursor.getInnerCursor());
    }

    @Test
    @DisplayName("内层游标为空时拒绝编码，不接受无游标翻页")
    void 空内层游标() {
        ExploreException exception = assertThrows(ExploreException.class,
                () -> codec.encode("er_01", "ecp_feed", " "));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
    }

    @Test
    @DisplayName("篡改 payload 导致校验失败")
    void 篡改() {
        String token = codec.encode("er_01", "ecp_feed", "inner-token");
        String decoded = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
        String tampered = decoded.replace("er_01", "er_02");
        String forged = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(tampered.getBytes(StandardCharsets.UTF_8));
        ExploreException exception = assertThrows(ExploreException.class, () -> codec.decode(forged));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
    }

    @Test
    @DisplayName("文章流游标不能当作社区流游标使用")
    void 拒绝跨类型游标() {
        String articleCursor = new ExploreCursorCodec().encode("er_01", "ecp_01", 10, "epi_01");
        assertThrows(ExploreException.class, () -> codec.decode(articleCursor));
    }

    @Test
    @DisplayName("畸形/空游标拒绝")
    void 畸形() {
        assertThrows(ExploreException.class, () -> codec.decode(null));
        assertThrows(ExploreException.class, () -> codec.decode(""));
        assertThrows(ExploreException.class, () -> codec.decode("not-base64!!"));
        assertThrows(ExploreException.class, () -> codec.decode("YWJj"));
    }
}
