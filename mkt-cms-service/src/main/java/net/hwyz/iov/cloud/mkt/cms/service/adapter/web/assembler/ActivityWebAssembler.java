package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.assembler;

import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ActivityPublishRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ActivityRequest;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ActivityCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ActivityPublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ActivityView;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ActivityAppService;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreImageLayout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 活动 Web 层视图装配。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.4 / §21.5：管理视图返回草稿与当前发布修订；手机列表与详情只暴露当前发布修订；
 * 互动计数不可用时输出 null 并标记 {@code interactionsUnavailable}，不得伪装 0。
 *
 * @author hwyz_leo
 */
public final class ActivityWebAssembler {

    private ActivityWebAssembler() {
    }

    /**
     * 新建 / 修改请求 → 命令
     *
     * @param activityId 活动标识（新建为 null）
     * @param request    请求
     * @param operator   操作人
     * @return 命令
     */
    public static ActivityCmd toCmd(String activityId, ActivityRequest request, String operator) {
        return ActivityCmd.builder()
                .activityId(activityId)
                .title(request.getTitle())
                .summary(request.getSummary())
                .regionText(request.getRegionText())
                .startAt(request.getStartAt())
                .endAt(request.getEndAt())
                .commentable(request.getCommentable())
                .likeable(request.getLikeable())
                .body(request.getBody())
                .images(request.getImages() == null ? null : request.getImages().stream()
                        .map(ExploreWebAssembler::toImage).toList())
                .lockVersion(request.getLockVersion())
                .operator(operator)
                .build();
    }

    /**
     * 发布请求 → 命令
     *
     * @param activityId 活动标识
     * @param request    发布请求
     * @param operator   操作人
     * @return 命令
     */
    public static ActivityPublishCmd toPublishCmd(String activityId, ActivityPublishRequest request,
                                                  String operator) {
        return ActivityPublishCmd.builder()
                .activityId(activityId)
                .requestId(request.getRequestId())
                .expectedCurrentRevisionId(request.getExpectedCurrentRevisionId())
                .lockVersion(request.getLockVersion())
                .operator(operator)
                .build();
    }

    /**
     * 管理列表视图（不含正文）
     *
     * @param data 活动视图
     * @return 列表项
     */
    public static Map<String, Object> toListView(ActivityView data) {
        return base(data, false);
    }

    /**
     * 管理详情视图（含正文）
     *
     * @param data 活动视图
     * @return 详情
     */
    public static Map<String, Object> toView(ActivityView data) {
        return base(data, true);
    }

    /**
     * 手机列表 / 详情视图（只暴露当前发布修订，含实时互动计数）
     *
     * @param data       活动视图
     * @param includeBody 是否包含正文
     * @return 手机视图
     */
    public static Map<String, Object> toMobileView(ActivityView data, boolean includeBody) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("activityId", data.getActivityId());
        view.put("phase", data.getPhase() == null ? null : data.getPhase().name());
        view.put("published", revisionView(data.getPublished(), includeBody));
        view.put("likeCount", data.getLikeCount());
        view.put("commentCount", data.getCommentCount());
        view.put("interactionsUnavailable", data.isInteractionsUnavailable());
        return view;
    }

    /**
     * 服务间只读目标状态视图（mkt-comm 契约）
     *
     * @param status 目标状态
     * @return 视图
     */
    public static Map<String, Object> toTargetStatusView(
            ActivityAppService.ActivityTargetStatus status) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("activityId", status.getActivityId());
        view.put("exists", status.isExists());
        view.put("interactable", status.isInteractable());
        view.put("commentable", status.isCommentable());
        view.put("likeable", status.isLikeable());
        view.put("status", status.getStatus());
        view.put("startAt", status.getStartAt());
        view.put("endAt", status.getEndAt());
        return view;
    }

    private static Map<String, Object> base(ActivityView data, boolean includeBody) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("activityId", data.getActivityId());
        view.put("status", data.getStatus() == null ? null : data.getStatus().name());
        view.put("publishState", data.getPublishState());
        view.put("phase", data.getPhase() == null ? null : data.getPhase().name());
        view.put("draft", revisionView(data.getDraft(), includeBody));
        view.put("published", revisionView(data.getPublished(), includeBody));
        view.put("hasUnpublishedChanges", data.isHasUnpublishedChanges());
        view.put("lockVersion", data.getLockVersion());
        view.put("likeCount", data.getLikeCount());
        view.put("commentCount", data.getCommentCount());
        view.put("interactionsUnavailable", data.isInteractionsUnavailable());
        ActivityRevision display = data.getPublished() != null ? data.getPublished() : data.getDraft();
        view.put("title", display == null ? null : display.getTitle());
        view.put("summary", display == null ? null : display.getSummary());
        view.put("regionText", display == null ? null : display.getRegionText());
        view.put("startAt", display == null ? null : display.getStartAt());
        view.put("endAt", display == null ? null : display.getEndAt());
        view.put("cover", display == null ? null : imageView(display.cover()));
        return view;
    }

    private static Map<String, Object> revisionView(ActivityRevision revision, boolean includeBody) {
        if (revision == null) {
            return null;
        }
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("revisionId", revision.getRevisionId());
        view.put("revisionNo", revision.getRevisionNo());
        view.put("title", revision.getTitle());
        view.put("summary", revision.getSummary());
        view.put("regionText", revision.getRegionText());
        view.put("startAt", revision.getStartAt());
        view.put("endAt", revision.getEndAt());
        view.put("commentable", revision.isCommentable());
        view.put("likeable", revision.isLikeable());
        view.put("contentType", revision.getContentType());
        view.put("contentHash", revision.getContentHash());
        view.put("cover", imageView(revision.cover()));
        view.put("images", imageViews(revision.getImages()));
        view.put("imageCount", revision.getImages() == null ? 0 : revision.getImages().size());
        view.put("imageLayout", ExploreImageLayout.of(
                revision.getImages() == null ? 0 : revision.getImages().size()));
        if (includeBody) {
            view.put("body", revision.getBody());
        }
        return view;
    }

    private static List<Map<String, Object>> imageViews(List<ActivityImage> images) {
        List<Map<String, Object>> views = new ArrayList<>();
        if (images == null) {
            return views;
        }
        for (ActivityImage image : images) {
            views.add(imageView(image));
        }
        return views;
    }

    private static Map<String, Object> imageView(ActivityImage image) {
        if (image == null) {
            return null;
        }
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("url", image.getUrl());
        view.put("width", image.getWidth());
        view.put("height", image.getHeight());
        view.put("mime", image.getMime());
        view.put("size", image.getSize());
        return view;
    }
}
