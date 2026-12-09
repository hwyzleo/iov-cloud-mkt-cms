package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExploreJson;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.HexSha256;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 活动修订内容哈希。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.2：hash 覆盖标题、摘要、地区、起止时间、评论/点赞开关、
 * 正文（确定性序列化后）与有序图片完整元数据；图片顺序或开关变化必须改变摘要。
 *
 * @author hwyz_leo
 */
public final class ActivityContentHash {

    private ActivityContentHash() {
    }

    /**
     * 计算规范化内容哈希
     *
     * @param title       标题
     * @param summary     摘要（可空）
     * @param regionText  地区
     * @param startAt     开始时间
     * @param endAt       结束时间
     * @param commentable 是否允许评论
     * @param likeable    是否允许点赞
     * @param contentType 正文格式
     * @param body        安全 HTML 正文
     * @param images      有序图集
     * @return SHA-256 十六进制摘要
     */
    public static String compute(String title, String summary, String regionText,
                                 Instant startAt, Instant endAt, boolean commentable, boolean likeable,
                                 String contentType, String body, List<ActivityImage> images) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", title);
        payload.put("summary", summary);
        payload.put("regionText", regionText);
        payload.put("startAt", startAt == null ? null : startAt.toString());
        payload.put("endAt", endAt == null ? null : endAt.toString());
        payload.put("commentable", commentable);
        payload.put("likeable", likeable);
        payload.put("contentType", contentType);
        payload.put("body", body);
        payload.put("images", imagePayload(images));
        return HexSha256.ofUtf8(ExploreJson.write(payload));
    }

    private static List<Map<String, Object>> imagePayload(List<ActivityImage> images) {
        List<Map<String, Object>> payload = new ArrayList<>();
        if (images == null) {
            return payload;
        }
        for (ActivityImage image : images) {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("url", image.getUrl());
            view.put("width", image.getWidth());
            view.put("height", image.getHeight());
            view.put("mime", image.getMime());
            view.put("size", image.getSize());
            payload.add(view);
        }
        return payload;
    }
}
