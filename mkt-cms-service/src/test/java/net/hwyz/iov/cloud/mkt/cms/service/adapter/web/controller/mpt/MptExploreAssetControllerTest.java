package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mpt;

import net.hwyz.iov.cloud.framework.security.annotation.Logical;
import net.hwyz.iov.cloud.framework.security.annotation.RequiresPermissions;
import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler.AgreementExceptionHandler;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExploreAssetAppService;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 探索页素材上传控制器权限与契约测试（MKT-CMS-DSN-CR-016 §7 / 评审修订 3）。
 * <p>
 * 售后服务组件图片上传复用既有探索页素材直传链路，权限扩展为
 * {@code mkt:cms:explore:add|edit OR mkt:cms:service:add|edit}（不改路径、不新增权限码）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("素材上传控制器 - 权限扩展与服务页复用")
class MptExploreAssetControllerTest {

    @Mock
    private ExploreAssetAppService assetAppService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        MptExploreAssetController controller = new MptExploreAssetController(assetAppService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new MappingJackson2MessageConverter())
                .build();
    }

    @Test
    @DisplayName("上传/确认接口权限注解：explore add/edit 之外接受 service add/edit，Logical.OR")
    void 权限注解扩展() throws Exception {
        List<String> expected = List.of("mkt:cms:explore:add", "mkt:cms:explore:edit",
                "mkt:cms:service:add", "mkt:cms:service:edit");
        for (String methodName : List.of("generate", "complete")) {
            Method method = null;
            for (Method candidate : MptExploreAssetController.class.getDeclaredMethods()) {
                if (candidate.getName().equals(methodName)) {
                    method = candidate;
                    break;
                }
            }
            assertNotNull(method, "缺少方法: " + methodName);
            RequiresPermissions permission = method.getAnnotation(RequiresPermissions.class);
            assertNotNull(permission, "缺少权限注解: " + methodName);
            assertEquals(Logical.OR, permission.logical());
            assertEquals(expected.size(), permission.value().length);
            for (String value : expected) {
                assertTrue(List.of(permission.value()).contains(value),
                        methodName + " 权限缺少: " + value);
            }
        }
        // 路由与接口路径保持不变
        assertEquals("/api/mpt/explore/v1/assets",
                MptExploreAssetController.class.getAnnotation(
                        org.springframework.web.bind.annotation.RequestMapping.class).value()[0]);
    }

    @Test
    @DisplayName("上传申请与确认接口契约保持：返回 objectId/uploadUrl 与 accessUrl")
    void 上传契约保持() throws Exception {
        Map<String, Object> generated = new LinkedHashMap<>();
        generated.put("objectId", "obj_1");
        generated.put("uploadUrl", "https://cos.example/put");
        when(assetAppService.generate("after-sales.png", "image/png", 1024L)).thenReturn(generated);
        mockMvc.perform(post("/api/mpt/explore/v1/assets/uploads")
                        .contentType("application/json")
                        .content("{\"originalFilename\":\"after-sales.png\","
                                + "\"contentType\":\"image/png\",\"size\":1024}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.objectId").value("obj_1"))
                .andExpect(jsonPath("$.data.uploadUrl").value("https://cos.example/put"));

        Map<String, Object> completed = new LinkedHashMap<>();
        completed.put("objectId", "obj_1");
        completed.put("accessUrl", "https://assets.example/after-sales.png");
        when(assetAppService.complete("obj_1")).thenReturn(completed);
        mockMvc.perform(post("/api/mpt/explore/v1/assets/uploads/obj_1/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.objectId").value("obj_1"))
                .andExpect(jsonPath("$.data.accessUrl")
                        .value("https://assets.example/after-sales.png"));
    }

    private static final class MappingJackson2MessageConverter extends MappingJackson2HttpMessageConverter {
        private MappingJackson2MessageConverter() {
            super(JsonTestSupport.objectMapper());
        }
    }
}
