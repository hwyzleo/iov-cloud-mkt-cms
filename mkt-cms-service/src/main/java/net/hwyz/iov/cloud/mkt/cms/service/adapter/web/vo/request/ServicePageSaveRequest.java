package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 服务页草稿整体保存请求。
 *
 * @author hwyz_leo
 */
@Data
public class ServicePageSaveRequest {

    @NotNull(message = "lockVersion 不能为空")
    private Integer lockVersion;

    /**
     * 页面级定向/灰度条件（受控 Schema，空/NULL 表示默认版本）
     */
    private List<Map<String, Object>> targeting;

    private List<Component> components;

    /**
     * 草稿组件
     */
    @Data
    public static class Component {

        @NotBlank(message = "组件类型不能为空")
        private String type;

        @NotNull(message = "组件排序不能为空")
        @Min(value = 0, message = "组件排序不得为负")
        private Integer sortNo;

        private Map<String, Object> config;

        private List<Map<String, Object>> conditions;

        private List<Item> items;
    }

    /**
     * 草稿条目
     */
    @Data
    public static class Item {

        @NotBlank(message = "入口 key 不能为空")
        private String entryKey;

        private String titleKey;

        private String subtitleKey;

        @Valid
        private ServiceIconRequest icon;

        @Valid
        private ServiceTargetRequest target;

        private String badge;

        private Boolean loginRequired;

        private List<Map<String, Object>> conditions;

        @NotNull(message = "条目排序不能为空")
        @Min(value = 0, message = "条目排序不得为负")
        private Integer sortNo;

        /**
         * 仅 SERVICE_BANNER 条目使用
         */
        private String imageUrl;
    }
}
