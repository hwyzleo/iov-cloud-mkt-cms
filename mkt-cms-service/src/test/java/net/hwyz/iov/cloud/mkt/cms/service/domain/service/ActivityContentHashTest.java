package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * 活动修订内容哈希敏感性测试（MKT-CMS-DSN-CR-008 / AT-036）。
 *
 * @author hwyz_leo
 */
@DisplayName("活动内容哈希")
class ActivityContentHashTest {

    private static final Instant START = Instant.parse("2026-12-09T10:00:00Z");

    private static final Instant END = Instant.parse("2026-12-10T10:00:00Z");

    @Test
    @DisplayName("相同输入哈希稳定，图片顺序变化改变摘要")
    void imageOrderChangesHash() {
        ActivityImage first = image("https://assets.example/a.png");
        ActivityImage second = image("https://assets.example/b.png");
        String base = ActivityContentHash.compute("标题", "摘要", "上海", START, END, true, true,
                "text/html; charset=utf-8", "<p>正文</p>", List.of(first, second));
        assertEquals(base, ActivityContentHash.compute("标题", "摘要", "上海", START, END, true, true,
                "text/html; charset=utf-8", "<p>正文</p>", List.of(first, second)));
        assertNotEquals(base, ActivityContentHash.compute("标题", "摘要", "上海", START, END, true, true,
                "text/html; charset=utf-8", "<p>正文</p>", List.of(second, first)));
    }

    @Test
    @DisplayName("摘要、开关、时间变化均改变摘要")
    void fieldSensitivity() {
        ActivityImage image = image("https://assets.example/a.png");
        String base = ActivityContentHash.compute("标题", null, "上海", START, END, true, true,
                "text/html; charset=utf-8", "<p>正文</p>", List.of(image));
        assertNotEquals(base, ActivityContentHash.compute("标题", "摘要", "上海", START, END, true, true,
                "text/html; charset=utf-8", "<p>正文</p>", List.of(image)));
        assertNotEquals(base, ActivityContentHash.compute("标题", null, "上海", START, END, false, true,
                "text/html; charset=utf-8", "<p>正文</p>", List.of(image)));
        assertNotEquals(base, ActivityContentHash.compute("标题", null, "上海", START, END.plusSeconds(1),
                true, true, "text/html; charset=utf-8", "<p>正文</p>", List.of(image)));
    }

    private ActivityImage image(String url) {
        return ActivityImage.builder().url(url).width(100).height(100).mime("image/png").size(1024L).build();
    }
}
