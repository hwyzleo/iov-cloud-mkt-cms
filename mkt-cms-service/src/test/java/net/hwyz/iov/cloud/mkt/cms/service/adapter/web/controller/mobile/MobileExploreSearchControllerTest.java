package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mobile;

import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler.AgreementExceptionHandler;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExploreSearchAppService;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPostItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchUserItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTopicRef;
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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 探索页聚合搜索手机契约测试（MKT-CMS-DSN-CR-011 §25.1.2 / §25.1.4 / AT-047、AT-048）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("手机探索页 - 聚合搜索契约/no-cache/无 ETag")
class MobileExploreSearchControllerTest {

    @Mock
    private ExploreSearchAppService searchAppService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        MobileExploreSearchController controller = new MobileExploreSearchController(searchAppService);
        MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
        converter.setObjectMapper(JsonTestSupport.objectMapper());
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(converter)
                .build();
    }

    @Test
    @DisplayName("五域分组返回、分域分页与 unavailable 语义，no-cache 且无 ETag")
    void 搜索契约() throws Exception {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("keyword", "星舰");
        view.put("posts", ExploreSearchPage.of(List.of(ExploreSearchPostItem.builder()
                .postId("p1").content("内容").images(List.of()).topics(List.of())
                .topicRefs(List.of(
                        ExploreTopicRef.builder().topicId("t1").name("星舰话题").build(),
                        ExploreTopicRef.builder().topicId("").name(null).build()))
                .groupId("").viewCount(1L).likeCount(2L).commentCount(3L).build()), 1L, 0, 10));
        view.put("users", ExploreSearchPage.of(List.of(ExploreSearchUserItem.builder()
                .userId("u1").nickname("昵称").avatarUrl("https://assets.example/u1.png").build()),
                1L, 0, 10));
        view.put("topics", ExploreSearchPage.unavailable(0, 10));
        view.put("groups", ExploreSearchPage.of(List.of(), 0L, 0, 10));
        view.put("activities", ExploreSearchPage.of(List.of(), 0L, 0, 10));
        when(searchAppService.search("星舰", 0, 10, 0, 10, 0, 10, 0, 10, 0, 10, null))
                .thenReturn(view);

        mockMvc.perform(get("/api/mobile/explore/v1/search")
                        .param("keyword", "星舰")
                        .param("postsPage", "0").param("postsSize", "10")
                        .param("usersPage", "0").param("usersSize", "10")
                        .param("topicsPage", "0").param("topicsSize", "10")
                        .param("groupsPage", "0").param("groupsSize", "10")
                        .param("activitiesPage", "0").param("activitiesSize", "10"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(jsonPath("$.data.keyword").value("星舰"))
                .andExpect(jsonPath("$.data.posts.total").value(1))
                .andExpect(jsonPath("$.data.posts.page").value(0))
                .andExpect(jsonPath("$.data.posts.size").value(10))
                .andExpect(jsonPath("$.data.posts.hasMore").value(false))
                .andExpect(jsonPath("$.data.posts.unavailable").value(false))
                .andExpect(jsonPath("$.data.posts.items[0].postId").value("p1"))
                .andExpect(jsonPath("$.data.posts.items[0].topicRefs[0].topicId").value("t1"))
                .andExpect(jsonPath("$.data.posts.items[0].topicRefs[0].name").value("星舰话题"))
                .andExpect(jsonPath("$.data.posts.items[0].topicRefs[1].topicId").value(""))
                .andExpect(jsonPath("$.data.posts.items[0].topicRefs[1].name")
                        .value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.data.users.items[0].nickname").value("昵称"))
                .andExpect(jsonPath("$.data.topics.unavailable").value(true))
                .andExpect(jsonPath("$.data.topics.items").isEmpty())
                .andExpect(jsonPath("$.data.groups.total").value(0))
                .andExpect(jsonPath("$.data.activities.unavailable").value(false));
    }

    @Test
    @DisplayName("条件请求头不生效：携带 If-None-Match 仍 200 且不回写 ETag")
    void 禁用条件请求() throws Exception {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("keyword", "星舰");
        view.put("posts", ExploreSearchPage.of(List.of(), 0L, 0, 10));
        view.put("users", ExploreSearchPage.of(List.of(), 0L, 0, 10));
        view.put("topics", ExploreSearchPage.of(List.of(), 0L, 0, 10));
        view.put("groups", ExploreSearchPage.of(List.of(), 0L, 0, 10));
        view.put("activities", ExploreSearchPage.of(List.of(), 0L, 0, 10));
        when(searchAppService.search("星舰", null, null, null, null, null, null, null, null, null, null, null))
                .thenReturn(view);

        mockMvc.perform(get("/api/mobile/explore/v1/search")
                        .param("keyword", "星舰")
                        .header("If-None-Match", "\"any\""))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(header().doesNotExist("ETag"));
    }

    @Test
    @DisplayName("缺少 keyword 返回 400 且错误码为 105009")
    void 缺少关键词() throws Exception {
        mockMvc.perform(get("/api/mobile/explore/v1/search"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("105009"));
    }
}
