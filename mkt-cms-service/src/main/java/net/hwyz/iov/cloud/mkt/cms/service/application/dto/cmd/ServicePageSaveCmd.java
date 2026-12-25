package net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd;

import lombok.Builder;
import lombok.Getter;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceIcon;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;

import java.util.List;
import java.util.Map;

/**
 * 服务页草稿保存命令（整体替换组件与条目）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
public class ServicePageSaveCmd {

    private final String pageCode;

    private final Integer lockVersion;

    private final List<Map<String, Object>> targeting;

    private final List<Component> components;

    private final String operator;

    /**
     * 草稿组件
     */
    @Getter
    @Builder
    public static class Component {

        private final String type;

        private final Integer sortNo;

        private final Map<String, Object> config;

        private final List<Map<String, Object>> conditions;

        private final List<Item> items;
    }

    /**
     * 草稿条目
     */
    @Getter
    @Builder
    public static class Item {

        private final String entryKey;

        private final String titleKey;

        private final String subtitleKey;

        private final ServiceIcon icon;

        private final ServiceTarget target;

        private final String badge;

        private final Boolean loginRequired;

        private final List<Map<String, Object>> conditions;

        private final Integer sortNo;

        /**
         * 仅 SERVICE_BANNER 条目使用
         */
        private final String imageUrl;
    }
}
