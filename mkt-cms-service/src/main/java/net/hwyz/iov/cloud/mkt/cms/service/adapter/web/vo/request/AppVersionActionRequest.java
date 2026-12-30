package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request;

import lombok.Data;

/**
 * App 版本动作请求（确认渠道/发布/停用，必须携带 lockVersion）。
 *
 * @author hwyz_leo
 */
@Data
public class AppVersionActionRequest {

    private Integer lockVersion;
}
