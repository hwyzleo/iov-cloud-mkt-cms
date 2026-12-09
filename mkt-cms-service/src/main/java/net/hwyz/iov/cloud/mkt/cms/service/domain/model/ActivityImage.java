package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 活动封面图元数据。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.2：复用探索页素材校验口径——仅允许 JPEG/PNG/WebP，
 * 必须记录宽高、MIME、大小与 HTTPS URL；有序图集首张为封面。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ActivityImage {

    private String url;

    private Integer width;

    private Integer height;

    private String mime;

    private Long size;

    /**
     * 转换为探索页通用图片结构（复用布局计算与视图装配）
     *
     * @return 通用图片
     */
    public ExploreImage toExploreImage() {
        return ExploreImage.builder()
                .url(url)
                .width(width)
                .height(height)
                .mime(mime)
                .size(size)
                .showInDetail(true)
                .build();
    }

    /**
     * 由通用图片结构构建
     *
     * @param image 通用图片
     * @return 活动图片
     */
    public static ActivityImage of(ExploreImage image) {
        return ActivityImage.builder()
                .url(image.getUrl())
                .width(image.getWidth())
                .height(image.getHeight())
                .mime(image.getMime())
                .size(image.getSize())
                .build();
    }
}
