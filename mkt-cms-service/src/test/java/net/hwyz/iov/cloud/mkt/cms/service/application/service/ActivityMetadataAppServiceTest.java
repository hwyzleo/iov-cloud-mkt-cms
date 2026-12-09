package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreHtmlPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 活动元数据测试（MKT-CMS-DSN-CR-008 / AT-036）。
 *
 * @author hwyz_leo
 */
@DisplayName("活动元数据")
class ActivityMetadataAppServiceTest {

    private final ActivityMetadataAppService service =
            new ActivityMetadataAppService(new ExploreHtmlPolicy(1048576, 1048576));

    @Test
    @DisplayName("下发图集/字段上限与正文上限")
    void limits() {
        Map<String, Object> view = service.metadata();
        assertEquals(9, view.get("maxImages"));
        assertEquals(64, view.get("titleMaxLength"));
        assertEquals(200, view.get("summaryMaxLength"));
        assertEquals(64, view.get("regionMaxLength"));
        assertEquals(1048576, view.get("bodyMaxBytes"));
        assertEquals(List.of("UPCOMING", "ONGOING", "ENDED"), view.get("phases"));
    }

    @Test
    @DisplayName("可配置目标类型包含 ACTIVITY 且排除只读生成的 POST/GROUP")
    void editableTargetTypes() {
        @SuppressWarnings("unchecked")
        List<String> types = (List<String>) service.metadata().get("editableTargetTypes");
        assertTrue(types.contains("ACTIVITY"));
        assertFalse(types.contains("POST"));
        assertFalse(types.contains("GROUP"));
    }
}
