package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 服务页页面版本（草稿 + 不可变发布版本 + 当前指针）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.2 / D-032：页面编码固定 SERVICE；版本 0 为唯一草稿（可改，乐观锁）；
 * 版本 &gt; 0 为不可变发布版本，targeting 为服务端求值的受控定向条件（默认版本为空）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ServicePage {

    private Long id;

    private String pageId;

    private String pageCode;

    private int pageVersion;

    private ServicePageStatus status;

    private List<Map<String, Object>> targeting;

    private String contentHash;

    private Instant effectiveAt;

    private Instant expireAt;

    private String requestId;

    private String requestHash;

    private String expectedReleaseId;

    private int lockVersion;

    private String publishedBy;

    private Instant publishedAt;

    private Instant offlineAt;

    private String createBy;

    private Instant createTime;

    private String modifyBy;

    private Instant modifyTime;

    /**
     * 新建服务页草稿（版本 0）
     *
     * @param pageId   页面标识
     * @param pageCode 页面编码
     * @param operator 操作人
     * @param now      服务端时间
     * @return 草稿
     */
    public static ServicePage draft(String pageId, String pageCode, String operator, Instant now) {
        return ServicePage.builder()
                .pageId(pageId)
                .pageCode(pageCode)
                .pageVersion(0)
                .status(ServicePageStatus.DRAFT)
                .targeting(List.of())
                .lockVersion(0)
                .createBy(operator)
                .createTime(now)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
    }

    /**
     * 保存草稿后递增乐观锁
     *
     * @param operator 操作人
     * @param now      服务端时间
     * @return 更新后的草稿
     */
    public ServicePage saved(String operator, Instant now) {
        return toBuilder()
                .lockVersion(lockVersion + 1)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
    }

    /**
     * 基于草稿创建不可变发布版本
     *
     * @param releaseId         发布版本标识
     * @param pageVersion       版本号（&gt;0）
     * @param status            发布状态
     * @param targeting         规范化定向条件
     * @param contentHash       内容哈希
     * @param effectiveAt       生效时间
     * @param expireAt          到期时间
     * @param requestId         幂等请求标识
     * @param requestHash       发布命令哈希
     * @param expectedReleaseId 发布前提
     * @param operator          操作人
     * @param now               服务端时间
     * @return 发布版本
     */
    public static ServicePage releaseOf(ServicePage draft, String releaseId, int pageVersion,
                                        ServicePageStatus status, List<Map<String, Object>> targeting,
                                        String contentHash, Instant effectiveAt, Instant expireAt,
                                        String requestId, String requestHash, String expectedReleaseId,
                                        String operator, Instant now) {
        return ServicePage.builder()
                .pageId(releaseId)
                .pageCode(draft.getPageCode())
                .pageVersion(pageVersion)
                .status(status)
                .targeting(targeting == null ? List.of() : targeting)
                .contentHash(contentHash)
                .effectiveAt(effectiveAt)
                .expireAt(expireAt)
                .requestId(requestId)
                .requestHash(requestHash)
                .expectedReleaseId(expectedReleaseId)
                .lockVersion(0)
                .publishedBy(operator)
                .publishedAt(now)
                .createBy(operator)
                .createTime(now)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
    }

    /**
     * 是否默认/兜底版本（无条件）
     *
     * @return true 表示无条件默认版本
     */
    public boolean unconditional() {
        return targeting == null || targeting.isEmpty();
    }

    /**
     * 切换版本状态
     *
     * @param target   目标状态
     * @param operator 操作人
     * @param now      服务端时间
     * @return 更新后的版本
     */
    public ServicePage withStatus(ServicePageStatus target, String operator, Instant now) {
        return toBuilder()
                .status(target)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
    }

    /**
     * 立即下线
     *
     * @param operator 操作人
     * @param now      服务端时间
     * @return 更新后的版本
     */
    public ServicePage offline(String operator, Instant now) {
        return toBuilder()
                .status(ServicePageStatus.OFFLINE)
                .offlineAt(now)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
    }
}
