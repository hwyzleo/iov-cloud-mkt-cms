package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request;

import lombok.Data;

/**
 * 服务页立即下线可选请求（参考探索页页面下线，可携带指针乐观锁与请求标识）。
 *
 * @author hwyz_leo
 */
@Data
public class ServicePageOfflineRequest {

    private Integer lockVersion;

    private String requestId;
}
