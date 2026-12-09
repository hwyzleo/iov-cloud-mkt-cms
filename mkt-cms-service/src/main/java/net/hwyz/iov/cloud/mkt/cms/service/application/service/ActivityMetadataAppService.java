package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreHtmlPolicy;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 活动元数据（服务端下发上限、枚举与可配置目标类型）。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.4 / AC-103：管理端不得硬编码上限与枚举；
 * 可配置目标类型由服务端下发，避免把只读生成类型当作可选项。
 *
 * @author hwyz_leo
 */
@Service
@RequiredArgsConstructor
public class ActivityMetadataAppService {

    private final ExploreHtmlPolicy htmlPolicy;

    /**
     * 活动管理元数据
     *
     * @return 元数据视图
     */
    public Map<String, Object> metadata() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("titleMaxLength", 64);
        view.put("summaryMaxLength", 200);
        view.put("regionMaxLength", 64);
        view.put("maxImages", 9);
        view.put("bodyMaxBytes", htmlPolicy.getMaxInputBytes());
        view.put("bodyContentType", "text/html; charset=utf-8");
        view.put("allowedImageMimeTypes", List.of("image/jpeg", "image/png", "image/webp"));
        view.put("phases", Arrays.stream(ActivityPhase.values()).map(Enum::name).toList());
        view.put("editableTargetTypes", Arrays.stream(ExploreTargetType.values())
                .filter(type -> !type.readOnlyGenerated())
                .map(Enum::name)
                .toList());
        view.put("interactionOwner", "mkt-comm");
        view.put("interactionBizType", "ACTIVITY");
        return view;
    }
}
