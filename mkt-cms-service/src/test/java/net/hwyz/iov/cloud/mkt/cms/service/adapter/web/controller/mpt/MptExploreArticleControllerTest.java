package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mpt;

import net.hwyz.iov.cloud.framework.security.annotation.RequiresPermissions;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.assembler.ExploreWebAssembler;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler.AgreementExceptionHandler;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExploreArticleReferenceView;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExploreArticleView;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExploreArticleAppService;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreArticleReferenceSourceType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticle;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleReference;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleRevision;
import net.hwyz.iov.cloud.mkt.cms.service.support.JsonTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 文章引用明细契约测试（MKT-CMS-DSN-CR-011 §24.1.1 / AT-044）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("MPT 探索页 - 文章引用明细契约")
class MptExploreArticleControllerTest {

    private static final String ARTICLE_ID = "at_01";

    @Mock
    private ExploreArticleAppService articleAppService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        MptExploreArticleController controller = new MptExploreArticleController(articleAppService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new MappingJackson2MessageConverter())
                .build();
    }

    @Test
    @DisplayName("引用明细返回四类引用字段与引用数")
    void 引用明细契约() throws Exception {
        ExploreArticleReference pageItem = ExploreArticleReference.builder()
                .sourceType(ExploreArticleReferenceSourceType.PAGE_ITEM)
                .channelCode("RECOMMEND")
                .channelName("推荐")
                .pageId("pg_7")
                .pageVersion(7)
                .pageStatus("PUBLISHED")
                .current(true)
                .draft(false)
                .componentType("ARTICLE_FEED")
                .componentId("cmp_1")
                .itemId("it_1")
                .sortNo(10)
                .build();
        ExploreArticleReference cardTarget = ExploreArticleReference.builder()
                .sourceType(ExploreArticleReferenceSourceType.CARD_TARGET)
                .cardId("cd_1")
                .cardName("春季活动")
                .cardRevisionId("crv_2")
                .revisionNo(2)
                .cardCurrent(true)
                .targetType(ExploreTargetType.ARTICLE)
                .build();
        when(articleAppService.references(ARTICLE_ID)).thenReturn(new ExploreArticleReferenceView(
                ARTICLE_ID, "OFFLINE", false, List.of(pageItem, cardTarget)));

        mockMvc.perform(get("/api/mpt/explore/v1/articles/" + ARTICLE_ID + "/references"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.articleId").value(ARTICLE_ID))
                .andExpect(jsonPath("$.data.publishState").value("OFFLINE"))
                .andExpect(jsonPath("$.data.deletable").value(false))
                .andExpect(jsonPath("$.data.referenceCount").value(2))
                .andExpect(jsonPath("$.data.references[0].sourceType").value("PAGE_ITEM"))
                .andExpect(jsonPath("$.data.references[0].channelName").value("推荐"))
                .andExpect(jsonPath("$.data.references[0].pageVersion").value(7))
                .andExpect(jsonPath("$.data.references[0].current").value(true))
                .andExpect(jsonPath("$.data.references[0].draft").value(false))
                .andExpect(jsonPath("$.data.references[0].componentType").value("ARTICLE_FEED"))
                .andExpect(jsonPath("$.data.references[0].sortNo").value(10))
                .andExpect(jsonPath("$.data.references[1].sourceType").value("CARD_TARGET"))
                .andExpect(jsonPath("$.data.references[1].cardName").value("春季活动"))
                .andExpect(jsonPath("$.data.references[1].revisionNo").value(2))
                .andExpect(jsonPath("$.data.references[1].targetType").value("ARTICLE"));
    }

    @Test
    @DisplayName("文章不存在时引用明细返回 105010")
    void 引用明细文章不存在() throws Exception {
        when(articleAppService.references(anyString()))
                .thenThrow(new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND, "文章不存在"));
        mockMvc.perform(get("/api/mpt/explore/v1/articles/at_missing/references"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("105010"));
    }

    @Test
    @DisplayName("列表视图不含引用数与引用明细（避免逐行聚合与 N+1）")
    void 列表不含引用明细() {
        ExploreArticle article = ExploreArticle.builder()
                .articleId(ARTICLE_ID)
                .status(ExploreContentStatus.OFFLINE)
                .currentRevisionId("arv_1")
                .lockVersion(1)
                .build();
        ExploreArticleRevision revision = ExploreArticleRevision.builder()
                .revisionId("arv_1")
                .articleId(ARTICLE_ID)
                .revisionNo(1)
                .images(List.of())
                .displayAt(Instant.parse("2026-12-11T10:00:00Z"))
                .build();
        Map<String, Object> view = ExploreWebAssembler.toArticleListView(
                new ExploreArticleView(article, revision, false));

        assertFalse(view.containsKey("references"));
        assertFalse(view.containsKey("referenceCount"));
        assertEquals("OFFLINE", view.get("publishState"));
        assertEquals(false, view.get("deletable"));
    }

    @Test
    @DisplayName("引用明细与删除使用 query/edit 权限注解")
    void 权限注解() throws Exception {
        Method references = MptExploreArticleController.class
                .getMethod("references", String.class);
        assertEquals("mkt:cms:explore:query",
                references.getAnnotation(RequiresPermissions.class).value()[0]);
        Method delete = MptExploreArticleController.class
                .getMethod("delete", String.class, Integer.class);
        assertEquals("mkt:cms:explore:edit",
                delete.getAnnotation(RequiresPermissions.class).value()[0]);
    }

    /**
     * 与运行形态一致的 JSON 转换器（JavaTimeModule + 非时间戳）
     */
    private static final class MappingJackson2MessageConverter extends MappingJackson2HttpMessageConverter {
        private MappingJackson2MessageConverter() {
            super(JsonTestSupport.objectMapper());
        }
    }
}
