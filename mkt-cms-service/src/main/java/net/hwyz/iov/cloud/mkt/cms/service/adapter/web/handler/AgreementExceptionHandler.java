package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler;

import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.framework.common.exception.ErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityException;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AgreementErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AgreementException;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 协议子域异常处理器。
 * <p>
 * MKT-CMS-DSN-CR-001 §7（D-005）：参数错误 400、无当前包/修订或草稿不存在 404、
 * 版本/发布/幂等冲突 409、数据源暂不可用 503；响应体仍是平台统一错误包装（含 traceId），
 * 不返回草稿、成功空包或部分协议正文。
 * <p>
 * MKT-CMS-DSN-CR-003 §6.3：探索页子域复用同一异常治理（105009～105017），
 * 参数校验错误按请求路径选择所属子域错误码，避免错误码串域。
 *
 * @author hwyz_leo
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class AgreementExceptionHandler {

    /**
     * App 版本管理子域业务异常（MKT-CMS-DSN-CR-017 §5）
     *
     * @param exception 业务异常
     * @param response  HTTP 响应（写入 no-store，避免错误被缓存）
     * @return 统一错误包装
     */
    @ExceptionHandler(AppVersionException.class)
    public ResponseEntity<ApiResponse<Void>> handleAppVersionException(AppVersionException exception,
                                                                       HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        ErrorCode errorCode = exception.getErrorCode();
        log.warn("App版本子域业务异常: code={}, message={}", errorCode.getCode(), exception.getMessage());
        return ResponseEntity.status(statusOfAppVersion(errorCode))
                .body(ApiResponse.fail(errorCode, exception.getMessage()));
    }

    /**
     * 探索页子域业务异常
     *
     * @param exception 业务异常
     * @param response  HTTP 响应（写入 no-store，避免错误被缓存）
     * @return 统一错误包装
     */
    @ExceptionHandler(ExploreException.class)
    public ResponseEntity<ApiResponse<Void>> handleExploreException(ExploreException exception,
                                                                   HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        ErrorCode errorCode = exception.getErrorCode();
        log.warn("探索页子域业务异常: code={}, message={}", errorCode.getCode(), exception.getMessage());
        return ResponseEntity.status(statusOfExplore(errorCode))
                .body(ApiResponse.fail(errorCode, exception.getMessage()));
    }

    /**
     * 活动子域业务异常
     *
     * @param exception 业务异常
     * @param response  HTTP 响应（写入 no-store，避免错误被缓存）
     * @return 统一错误包装
     */
    @ExceptionHandler(ActivityException.class)
    public ResponseEntity<ApiResponse<Void>> handleActivityException(ActivityException exception,
                                                                    HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        ErrorCode errorCode = exception.getErrorCode();
        log.warn("活动子域业务异常: code={}, message={}", errorCode.getCode(), exception.getMessage());
        return ResponseEntity.status(statusOfActivity(errorCode))
                .body(ApiResponse.fail(errorCode, exception.getMessage()));
    }

    /**
     * 服务页子域业务异常（MKT-CMS-DSN-CR-013 §27.8）
     *
     * @param exception 业务异常
     * @param response  HTTP 响应（写入 no-store，避免错误被缓存）
     * @return 统一错误包装
     */
    @ExceptionHandler(ServiceException.class)
    public ResponseEntity<ApiResponse<Void>> handleServiceException(ServiceException exception,
                                                                    HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        ErrorCode errorCode = exception.getErrorCode();
        log.warn("服务页子域业务异常: code={}, message={}", errorCode.getCode(), exception.getMessage());
        return ResponseEntity.status(statusOfService(errorCode))
                .body(ApiResponse.fail(errorCode, exception.getMessage()));
    }

    /**
     * 协议子域业务异常
     *
     * @param exception 业务异常
     * @param response  HTTP 响应（写入 no-store，避免错误被缓存）
     * @return 统一错误包装
     */
    @ExceptionHandler(AgreementException.class)
    public ResponseEntity<ApiResponse<Void>> handleAgreementException(AgreementException exception,
                                                                     HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        ErrorCode errorCode = exception.getErrorCode();
        log.warn("协议子域业务异常: code={}, message={}", errorCode.getCode(), exception.getMessage());
        return ResponseEntity.status(statusOf(errorCode))
                .body(ApiResponse.fail(errorCode, exception.getMessage()));
    }

    /**
     * 请求体字段校验失败
     *
     * @param exception 校验异常
     * @return 400 + 参数校验错误码
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<ApiResponse<Void>> handleValidation(BindException exception) {
        String detail = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .orElse("请求参数校验失败");
        return badRequest(detail);
    }

    /**
     * 缺少必填请求参数
     *
     * @param exception 缺参异常
     * @return 400 + 参数校验错误码
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParameter(MissingServletRequestParameterException exception) {
        return badRequest("缺少必填参数: " + exception.getParameterName());
    }

    /**
     * 参数类型不匹配
     *
     * @param exception 类型异常
     * @return 400 + 参数校验错误码
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return badRequest("参数类型不合法: " + exception.getName());
    }

    /**
     * 请求体不可解析
     *
     * @param exception 解析异常
     * @return 400 + 参数校验错误码
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadable(HttpMessageNotReadableException exception) {
        log.warn("协议请求体解析失败: {}", exception.getMessage());
        return badRequest("请求体格式不合法");
    }

    private ResponseEntity<ApiResponse<Void>> badRequest(String detail) {
        log.warn("CMS 请求参数错误: {}", detail);
        boolean appVersionRequest = isAppVersionRequest();
        if (appVersionRequest
                && RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                && attributes.getResponse() != null) {
            attributes.getResponse().setHeader("Cache-Control", "no-store");
        }
        ErrorCode errorCode = appVersionRequest
                ? AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT
                : (isServiceRequest()
                ? ServiceErrorCode.SERVICE_INVALID_ARGUMENT
                : (isActivityRequest()
                ? ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT
                : (isExploreRequest()
                ? ExploreErrorCode.EXPLORE_INVALID_ARGUMENT
                : AgreementErrorCode.AGREEMENT_INVALID_ARGUMENT)));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.fail(errorCode, detail));
    }

    private boolean isAppVersionRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            String uri = attributes.getRequest().getRequestURI();
            return uri != null && (uri.startsWith("/api/mpt/app-version")
                    || uri.startsWith("/api/mobile/app/version"));
        }
        return false;
    }

    private HttpStatus statusOfAppVersion(ErrorCode errorCode) {
        String code = errorCode.getCode();
        if (AppVersionErrorCode.APP_VERSION_NOT_FOUND.getCode().equals(code)) {
            return HttpStatus.NOT_FOUND;
        }
        if (AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED.getCode().equals(code)
                || AppVersionErrorCode.APP_VERSION_CONFLICT.getCode().equals(code)
                || AppVersionErrorCode.APP_VERSION_STATE_CONFLICT.getCode().equals(code)) {
            return HttpStatus.CONFLICT;
        }
        return HttpStatus.BAD_REQUEST;
    }

    private boolean isServiceRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            String uri = attributes.getRequest().getRequestURI();
            return uri != null && (uri.startsWith("/api/mpt/service")
                    || uri.startsWith("/api/mobile/service"));
        }
        return false;
    }

    private HttpStatus statusOfService(ErrorCode errorCode) {
        String code = errorCode.getCode();
        if (ServiceErrorCode.SERVICE_PAGE_NOT_FOUND.getCode().equals(code)) {
            return HttpStatus.NOT_FOUND;
        }
        if (ServiceErrorCode.SERVICE_VERSION_CONFLICT.getCode().equals(code)
                || ServiceErrorCode.SERVICE_PUBLISH_CONFLICT.getCode().equals(code)
                || ServiceErrorCode.SERVICE_IDEMPOTENCY_CONFLICT.getCode().equals(code)
                || ServiceErrorCode.SERVICE_SCHEDULE_CONFLICT.getCode().equals(code)) {
            return HttpStatus.CONFLICT;
        }
        if (ServiceErrorCode.SERVICE_TEMPORARILY_UNAVAILABLE.getCode().equals(code)) {
            return HttpStatus.SERVICE_UNAVAILABLE;
        }
        return HttpStatus.BAD_REQUEST;
    }

    private boolean isActivityRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            String uri = attributes.getRequest().getRequestURI();
            return uri != null && (uri.startsWith("/api/mpt/activity")
                    || uri.startsWith("/api/mobile/activity")
                    || uri.startsWith("/api/service/content/v1/activity-interaction-targets"));
        }
        return false;
    }

    private HttpStatus statusOfActivity(ErrorCode errorCode) {
        String code = errorCode.getCode();
        if (ActivityErrorCode.ACTIVITY_NOT_FOUND.getCode().equals(code)) {
            return HttpStatus.NOT_FOUND;
        }
        if (ActivityErrorCode.ACTIVITY_VERSION_CONFLICT.getCode().equals(code)
                || ActivityErrorCode.ACTIVITY_PUBLISH_CONFLICT.getCode().equals(code)
                || ActivityErrorCode.ACTIVITY_IDEMPOTENCY_CONFLICT.getCode().equals(code)
                || ActivityErrorCode.ACTIVITY_STATE_CONFLICT.getCode().equals(code)) {
            return HttpStatus.CONFLICT;
        }
        return HttpStatus.BAD_REQUEST;
    }

    private boolean isExploreRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            String uri = attributes.getRequest().getRequestURI();
            return uri != null && (uri.startsWith("/api/mpt/explore")
                    || uri.startsWith("/api/mobile/explore"));
        }
        return false;
    }

    private HttpStatus statusOfExplore(ErrorCode errorCode) {
        String code = errorCode.getCode();
        if (ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND.getCode().equals(code)
                || ExploreErrorCode.EXPLORE_PAGE_NOT_FOUND.getCode().equals(code)) {
            return HttpStatus.NOT_FOUND;
        }
        if (ExploreErrorCode.EXPLORE_VERSION_CONFLICT.getCode().equals(code)
                || ExploreErrorCode.EXPLORE_PUBLISH_CONFLICT.getCode().equals(code)
                || ExploreErrorCode.EXPLORE_IDEMPOTENCY_CONFLICT.getCode().equals(code)
                || ExploreErrorCode.EXPLORE_SCHEDULE_CONFLICT.getCode().equals(code)
                || ExploreErrorCode.EXPLORE_RELEASE_CHANGED.getCode().equals(code)) {
            return HttpStatus.CONFLICT;
        }
        if (ExploreErrorCode.EXPLORE_TEMPORARILY_UNAVAILABLE.getCode().equals(code)) {
            return HttpStatus.SERVICE_UNAVAILABLE;
        }
        return HttpStatus.BAD_REQUEST;
    }

    private HttpStatus statusOf(ErrorCode errorCode) {
        String code = errorCode.getCode();
        if (AgreementErrorCode.AGREEMENT_CURRENT_NOT_FOUND.getCode().equals(code)
                || AgreementErrorCode.AGREEMENT_REVISION_NOT_FOUND.getCode().equals(code)
                || AgreementErrorCode.AGREEMENT_DRAFT_NOT_FOUND.getCode().equals(code)) {
            return HttpStatus.NOT_FOUND;
        }
        if (AgreementErrorCode.AGREEMENT_VERSION_CONFLICT.getCode().equals(code)
                || AgreementErrorCode.AGREEMENT_PUBLISH_CONFLICT.getCode().equals(code)
                || AgreementErrorCode.AGREEMENT_IDEMPOTENCY_CONFLICT.getCode().equals(code)) {
            return HttpStatus.CONFLICT;
        }
        if (AgreementErrorCode.AGREEMENT_TEMPORARILY_UNAVAILABLE.getCode().equals(code)) {
            return HttpStatus.SERVICE_UNAVAILABLE;
        }
        return HttpStatus.BAD_REQUEST;
    }
}
