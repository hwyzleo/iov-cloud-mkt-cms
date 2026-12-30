package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler;

import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * App 版本子域异常映射测试（MKT-CMS-DSN-CR-017 §5 / AC-187）。
 *
 * @author hwyz_leo
 */
@DisplayName("App版本错误码 - 400/404/409/409/409 映射且 no-store")
class AppVersionExceptionHandlerTest {

    private final AgreementExceptionHandler handler = new AgreementExceptionHandler();

    @Test
    @DisplayName("105031 参数错误映射 400")
    void 参数错误映射() {
        assertStatus(HttpStatus.BAD_REQUEST, AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT);
    }

    @Test
    @DisplayName("105032 不存在映射 404")
    void 不存在映射() {
        assertStatus(HttpStatus.NOT_FOUND, AppVersionErrorCode.APP_VERSION_NOT_FOUND);
    }

    @Test
    @DisplayName("105033 渠道未确认/强制策略前提失败映射 409")
    void 渠道未确认映射() {
        assertStatus(HttpStatus.CONFLICT, AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED);
    }

    @Test
    @DisplayName("105034 乐观锁冲突映射 409")
    void 乐观锁冲突映射() {
        assertStatus(HttpStatus.CONFLICT, AppVersionErrorCode.APP_VERSION_CONFLICT);
    }

    @Test
    @DisplayName("105035 状态/唯一性冲突映射 409")
    void 状态冲突映射() {
        assertStatus(HttpStatus.CONFLICT, AppVersionErrorCode.APP_VERSION_STATE_CONFLICT);
    }

    @Test
    @DisplayName("错误响应保持统一包装与 traceId 字段，且不缓存")
    void 错误包装() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        ResponseEntity<ApiResponse<Void>> entity = handler.handleAppVersionException(
                new AppVersionException(AppVersionErrorCode.APP_VERSION_STATE_CONFLICT, "重复版本号"),
                response);
        assertEquals(HttpStatus.CONFLICT, entity.getStatusCode());
        assertEquals("no-store", response.getHeader("Cache-Control"));
        ApiResponse<Void> body = entity.getBody();
        assertEquals("105035", body.getCode());
        assertEquals("重复版本号", body.getMessage());
        assertEquals(null, body.getData());
    }

    @Test
    @DisplayName("错误码枚举值 105031～105035 与既有 105001～105030 不重叠")
    void 错误码段() {
        assertEquals("105031", AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT.getCode());
        assertEquals("105032", AppVersionErrorCode.APP_VERSION_NOT_FOUND.getCode());
        assertEquals("105033", AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED.getCode());
        assertEquals("105034", AppVersionErrorCode.APP_VERSION_CONFLICT.getCode());
        assertEquals("105035", AppVersionErrorCode.APP_VERSION_STATE_CONFLICT.getCode());
    }

    private void assertStatus(HttpStatus expected, AppVersionErrorCode errorCode) {
        MockHttpServletResponse response = new MockHttpServletResponse();
        ResponseEntity<ApiResponse<Void>> entity = handler.handleAppVersionException(
                new AppVersionException(errorCode), response);
        assertEquals(expected, entity.getStatusCode());
        assertEquals(errorCode.getCode(), entity.getBody().getCode());
        assertEquals("no-store", response.getHeader("Cache-Control"));
    }
}
