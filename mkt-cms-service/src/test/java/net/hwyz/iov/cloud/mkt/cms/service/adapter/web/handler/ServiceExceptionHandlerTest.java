package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler;

import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mpt.MptServicePageController;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServicePageAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServicePublishAppService;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 服务页子域参数校验错误按请求路径映射 105024（不串域到 105009/105001）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("服务页异常治理按路径分域")
class ServiceExceptionHandlerTest {

    @Mock
    private ServicePageAppService pageAppService;
    @Mock
    private ServicePublishAppService publishAppService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        MptServicePageController controller = new MptServicePageController(pageAppService, publishAppService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new MappingJackson2MessageConverter())
                .build();
    }

    @Test
    @DisplayName("管理端服务路径参数校验失败返回 105024（而非 105009/105001）")
    void 管理路径参数错误映射105024() throws Exception {
        mockMvc.perform(put("/api/mpt/service/v1/pages/SERVICE")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(105024))
                .andExpect(jsonPath("$.message").exists());
    }

    private static final class MappingJackson2MessageConverter extends MappingJackson2HttpMessageConverter {
        private MappingJackson2MessageConverter() {
            super(JsonTestSupport.objectMapper());
        }
    }
}
