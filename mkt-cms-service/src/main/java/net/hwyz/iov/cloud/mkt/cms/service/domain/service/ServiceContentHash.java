package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.util.HexSha256;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceJson;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务页内容哈希（组件/条目/页面规范化载荷 SHA-256）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.2 / §27.3：哈希覆盖组件配置、服务端条件、条目字段、
 * target、图标与物化展示快照；任何字段或顺序变化都改变上游摘要，摘要基于确定性键排序 JSON。
 *
 * @author hwyz_leo
 */
public final class ServiceContentHash {

    private ServiceContentHash() {
    }

    /**
     * 计算条目的内容哈希
     *
     * @param item 条目
     * @return SHA-256 十六进制摘要
     */
    public static String itemHash(ServicePageItem item) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("entryKey", item.getEntryKey());
        payload.put("titleKey", item.getTitleKey());
        payload.put("subtitleKey", item.getSubtitleKey());
        payload.put("iconKind", item.getIconKind() == null ? null : item.getIconKind().name());
        payload.put("iconValue", item.getIconValue());
        ServiceTarget target = item.getTarget() == null ? ServiceTarget.none() : item.getTarget();
        payload.put("target", target.normalized().toView());
        payload.put("badge", item.getBadge());
        payload.put("loginRequired", item.isLoginRequired());
        payload.put("conditions", item.conditionView());
        payload.put("sortNo", item.getSortNo());
        payload.put("displaySnapshot", item.snapshotView());
        return HexSha256.ofUtf8(ServiceJson.write(payload));
    }

    /**
     * 计算组件的内容哈希（包含所属条目哈希有序列表）
     *
     * @param component 组件
     * @param items     条目列表（按 sortNo 排序）
     * @return SHA-256 十六进制摘要
     */
    public static String componentHash(ServicePageComponent component, List<ServicePageItem> items) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("componentType", component.getComponentType() == null
                ? null : component.getComponentType().name());
        payload.put("sortNo", component.getSortNo());
        payload.put("config", component.configView());
        payload.put("conditions", component.conditionView());
        List<String> itemHashes = new ArrayList<>();
        if (items != null) {
            for (ServicePageItem item : items) {
                String hash = item.getContentHash();
                itemHashes.add(hash == null || hash.isEmpty() ? itemHash(item) : hash);
            }
        }
        payload.put("itemHashes", itemHashes);
        return HexSha256.ofUtf8(ServiceJson.write(payload));
    }

    /**
     * 计算页面版本快照的内容哈希（组件按 sortNo 排序）
     *
     * @param page           页面
     * @param componentHashes 组件哈希有序列表
     * @return SHA-256 十六进制摘要
     */
    public static String pageHash(ServicePage page, List<String> componentHashes) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("pageCode", page.getPageCode());
        payload.put("targeting", page.getTargeting() == null ? List.of() : page.getTargeting());
        payload.put("componentHashes", componentHashes == null ? List.of() : componentHashes);
        return HexSha256.ofUtf8(ServiceJson.write(payload));
    }
}
