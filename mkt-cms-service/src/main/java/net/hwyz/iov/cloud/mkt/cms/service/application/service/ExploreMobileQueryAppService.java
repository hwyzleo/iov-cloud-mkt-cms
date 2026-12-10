package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExploreComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreChannelStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreItemType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExplorePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreSourceType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticle;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCard;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreChannel;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreChannelRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreComponentView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCursor;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreArticleRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreCardRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreChannelRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExplorePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreCursorCodec;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreImageLayout;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreCardGallery;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ExploreProperties;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 探索页手机端只读查询应用服务。
 * <p>
 * MKT-CMS-DSN-CR-003 §6.2 / D-014：仅返回当前有效发布版本与已发布、未下线内容；
 * 信息流使用同一发布版本内的 keyset 物理分页；无当前页面返回 105011；
 * 翻页 releaseId 不再是当前版本返回 105017。
 *
 * @author hwyz_leo
 */
@Service
@RequiredArgsConstructor
public class ExploreMobileQueryAppService {

    private final ExploreChannelRepository channelRepository;
    private final ExplorePageRepository pageRepository;
    private final ExploreArticleRepository articleRepository;
    private final ExploreCardRepository cardRepository;
    private final ExplorePageContentService contentService;
    private final ExploreCommunityComponentService communityComponentService;
    private final ExploreActivityFeedService activityFeedService;
    private final ExploreCursorCodec cursorCodec;
    private final ExploreProperties properties;
    private final Clock clock;

    /**
     * 已启用且有当前有效页面的频道
     *
     * @return 频道列表
     */
    public List<Map<String, Object>> channels() {
        Instant now = Instant.now(clock);
        return channelRepository.findEnabledWithCurrent(now).stream()
                .map(this::channelView)
                .collect(Collectors.toList());
    }

    /**
     * 频道当前页面（含信息流首页）
     *
     * @param channelCode 频道编码
     * @param pageSize    信息流页大小
     * @return 页面视图
     */
    public ExplorePageView currentPage(String channelCode, Integer pageSize) {
        Instant now = Instant.now(clock);
        int size = normalizePageSize(pageSize);
        ExploreChannel channel = requireMobileChannel(channelCode);
        ExplorePage page = requireCurrentPage(channel.getChannelCode(), now);
        List<ExploreComponentView> components = new ArrayList<>();
        for (ExploreComponentData data : contentService.load(page.getPageId())) {
            ExploreComponentType type = data.getComponent().getComponentType();
            if (type.community()) {
                components.add(communityComponentService.firstScreen(data.getComponent(),
                        page.getPageId(), size));
            } else if (type.activityFeed()) {
                // MKT-CMS-DSN-CR-009 §22.4 / D-028-1：活动列表零条目，读取时实时查询（受 maxItems 约束）
                components.add(activityFeedService.firstScreen(data.getComponent()));
            } else if (type == ExploreComponentType.ARTICLE_FEED) {
                components.add(buildFeedComponent(data, size, now));
            } else {
                List<Map<String, Object>> items = visibleItems(data.getItems(), now).stream()
                        .map(ExplorePageItem::displayView).toList();
                components.add(ExploreComponentView.builder()
                        .type(type.name())
                        .componentId(data.getComponent().getComponentId())
                        .sortNo(data.getComponent().getSortNo())
                        .config(componentConfig(type, data.getComponent().configView()))
                        .items(new ArrayList<>(items))
                        .hasMore(false)
                        .build());
            }
        }
        return pageView(channel, page, components, false);
    }

    /**
     * 信息流翻页（同一发布版本 keyset）
     *
     * @param channelCode 频道编码
     * @param componentId 首页返回的文章流组件标识
     * @param releaseId   首页返回的发布版本
     * @param cursor      不透明游标
     * @param pageSize    页大小
     * @return 信息流分页
     */
    public Map<String, Object> articleFeed(String channelCode, String componentId, String releaseId, String cursor,
                                           Integer pageSize) {
        Instant now = Instant.now(clock);
        int size = normalizePageSize(pageSize);
        ExploreChannel channel = requireMobileChannel(channelCode);
        ExplorePage page = requireCurrentPage(channel.getChannelCode(), now);
        if (!page.getPageId().equals(releaseId)) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_RELEASE_CHANGED,
                    "发布版本已变化，请刷新探索页首页");
        }
        ExploreComponentData feed = null;
        for (ExploreComponentData data : contentService.load(page.getPageId())) {
            if (data.getComponent().getComponentType() == ExploreComponentType.ARTICLE_FEED
                    && data.getComponent().getComponentId().equals(componentId)) {
                feed = data;
                break;
            }
        }
        if (feed == null) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                    "文章流组件不存在或不属于当前发布版本");
        }
        Integer lastSortNo = null;
        String lastItemId = null;
        if (StringUtils.hasText(cursor)) {
            ExploreCursor decoded = cursorCodec.decode(cursor);
            if (!releaseId.equals(decoded.getReleaseId())) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_RELEASE_CHANGED,
                        "游标所属发布版本已变化，请刷新探索页首页");
            }
            if (!feed.getComponent().getComponentId().equals(decoded.getComponentId())) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "游标组件不匹配");
            }
            lastSortNo = decoded.getSortNo();
            lastItemId = decoded.getItemId();
        }
        List<ExplorePageItem> raw = pageRepository.feedPage(feed.getComponent().getComponentId(),
                lastSortNo, lastItemId, size + 1);
        boolean hasMore = raw.size() > size;
        List<ExplorePageItem> pageItems = hasMore ? raw.subList(0, size) : raw;
        List<ExplorePageItem> visible = visibleItems(pageItems, now);
        String nextCursor = hasMore
                ? cursorCodec.encode(releaseId, feed.getComponent().getComponentId(),
                raw.get(size - 1).getSortNo(), raw.get(size - 1).getItemId())
                : null;
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("releaseId", releaseId);
        view.put("componentId", feed.getComponent().getComponentId());
        view.put("items", visible.stream().map(ExplorePageItem::displayView).toList());
        view.put("hasMore", hasMore);
        if (nextCursor != null) {
            view.put("nextCursor", nextCursor);
        }
        return view;
    }

    /**
     * 社区信息流翻页（MKT-CMS-DSN-CR-007 §20.3）
     * <p>
     * 游标信封绑定 {@code releaseId + componentId}；跨组件 105009，版本变化 105017，
     * 社区不可用 105016（不得以空列表伪造末页）。
     *
     * @param channelCode 频道编码
     * @param componentId 首页返回的社区信息流组件标识
     * @param releaseId   首页返回的发布版本
     * @param cursor      CMS 游标信封
     * @param pageSize    页大小
     * @return 翻页视图
     */
    public Map<String, Object> communityFeed(String channelCode, String componentId, String releaseId,
                                             String cursor, Integer pageSize) {
        Instant now = Instant.now(clock);
        int size = normalizePageSize(pageSize);
        requireMobileChannel(channelCode);
        ExplorePage page = requireCurrentPage(channelCode, now);
        if (!page.getPageId().equals(releaseId)) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_RELEASE_CHANGED,
                    "发布版本已变化，请刷新探索页首页");
        }
        ExplorePageComponent component = requireCommunityComponent(page.getPageId(), componentId,
                ExploreComponentType.COMMUNITY_FEED);
        return communityComponentService.feedPage(component, releaseId, cursor, size);
    }

    /**
     * 社区群组翻页（MKT-CMS-DSN-CR-007 §20.3，社区侧 offset 分页）
     *
     * @param channelCode 频道编码
     * @param componentId 首页返回的社区群组组件标识
     * @param releaseId   首页返回的发布版本
     * @param page        页码（从 0 开始）
     * @param size        页大小
     * @return 翻页视图
     */
    public Map<String, Object> communityGroups(String channelCode, String componentId, String releaseId,
                                               Integer page, Integer size) {
        Instant now = Instant.now(clock);
        int pageSize = normalizePageSize(size);
        int pageNo = page == null ? 0 : page;
        if (pageNo < 0) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "page 不得为负");
        }
        requireMobileChannel(channelCode);
        ExplorePage current = requireCurrentPage(channelCode, now);
        if (!current.getPageId().equals(releaseId)) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_RELEASE_CHANGED,
                    "发布版本已变化，请刷新探索页首页");
        }
        ExplorePageComponent component = requireCommunityComponent(current.getPageId(), componentId,
                ExploreComponentType.COMMUNITY_GROUP);
        return communityComponentService.groupPage(component, releaseId, pageNo, pageSize);
    }

    private ExplorePageComponent requireCommunityComponent(String pageId, String componentId,
                                                           ExploreComponentType expected) {
        return requireDynamicComponent(pageId, componentId, expected, "社区");
    }

    /**
     * 活动列表翻页（MKT-CMS-DSN-CR-009 §22.4 / D-028-3）
     * <p>
     * 校验顺序：频道与当前页面（105011）→ 发布版本（105017）→ 发布版本内组件定位与类型（105009）；
     * 页码物理分页，复用活动列表「PUBLISHED 且未结束，startAt ASC + activityId ASC」语义。
     *
     * @param channelCode 频道编码
     * @param componentId 首页返回的活动列表组件标识
     * @param releaseId   首页返回的发布版本
     * @param page        页码（从 0 开始）
     * @param size        页大小
     * @return 翻页视图
     */
    public Map<String, Object> activityFeed(String channelCode, String componentId, String releaseId,
                                            Integer page, Integer size) {
        Instant now = Instant.now(clock);
        int pageSize = normalizePageSize(size);
        int pageNo = normalizePageNo(page);
        requireMobileChannel(channelCode);
        ExplorePage current = requireCurrentPage(channelCode, now);
        if (!current.getPageId().equals(releaseId)) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_RELEASE_CHANGED,
                    "发布版本已变化，请刷新探索页首页");
        }
        ExplorePageComponent component = requireDynamicComponent(current.getPageId(), componentId,
                ExploreComponentType.ACTIVITY_FEED, "活动列表");
        return activityFeedService.feedPage(component, releaseId, pageNo, pageSize);
    }

    private int normalizePageNo(Integer page) {
        int pageNo = page == null ? 0 : page;
        if (pageNo < 0) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "page 不得为负");
        }
        return pageNo;
    }

    /**
     * 在当前发布版本内按 componentId 定位零条目动态组件并校验类型
     *
     * @param pageId      发布版本（页面）标识
     * @param componentId 组件标识
     * @param expected    期望组件类型
     * @param label       日志与错误文案标签
     * @return 组件
     */
    private ExplorePageComponent requireDynamicComponent(String pageId, String componentId,
                                                         ExploreComponentType expected, String label) {
        if (!StringUtils.hasText(componentId)) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                    "缺少" + label + "组件标识");
        }
        for (ExploreComponentData data : contentService.load(pageId)) {
            if (componentId.equals(data.getComponent().getComponentId())) {
                if (data.getComponent().getComponentType() != expected) {
                    throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                            label + "组件类型不匹配: " + componentId);
                }
                return data.getComponent();
            }
        }
        throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                label + "组件不存在或不属于当前发布版本");
    }

    /**
     * 文章详情（仅已发布且未下线的指定修订）
     *
     * @param articleId  文章标识
     * @param revisionId 修订标识
     * @return 文章详情
     */
    public Map<String, Object> articleDetail(String articleId, String revisionId) {
        ExploreArticle article = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> notFound("文章不存在"));
        if (article.getStatus() != ExploreContentStatus.PUBLISHED) {
            throw notFound("文章已下线");
        }
        ExploreArticleRevision revision = articleRepository.findRevision(revisionId)
                .orElseThrow(() -> notFound("文章修订不存在"));
        if (!articleId.equals(revision.getArticleId())
                || revision.getStatus() != ExploreRevisionStatus.PUBLISHED) {
            throw notFound("文章修订未发布");
        }
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("articleId", article.getArticleId());
        view.put("revisionId", revision.getRevisionId());
        view.put("sourceType", article.getSourceType().name());
        view.put("title", revision.getTitle());
        view.put("summary", revision.getSummary());
        List<ExploreImage> images = articleRepository.findRevisionImages(revisionId);
        if (images.isEmpty() && revision.getCover() != null) {
            images = List.of(revision.getCover());
        }
        view.put("cover", imageView(images.isEmpty() ? null : images.get(0)));
        view.put("images", images.stream().map(this::imageView).toList());
        view.put("imageCount", images.size());
        view.put("imageLayout", ExploreImageLayout.of(images.size()));
        view.put("authorName", revision.getAuthorName());
        view.put("authorAvatarUrl", revision.getAuthorAvatarUrl());
        view.put("displayAt", iso(revision.getDisplayAt()));
        view.put("contentHash", revision.getContentHash());
        view.put("publishedAt", iso(revision.getPublishedAt()));
        if (article.getSourceType() == ExploreSourceType.OFFICIAL) {
            view.put("contentType", revision.getContentType());
            view.put("body", revision.getBody());
        } else {
            view.put("sourceContentId", revision.getSourceContentId());
            view.put("nativeRouteCode", revision.getNativeRouteCode());
        }
        return view;
    }

    /**
     * 卡片详情（指定已发布修订 + 稳定分页文章）
     *
     * @param cardId     卡片标识
     * @param revisionId 修订标识
     * @param cursor     不透明游标
     * @param pageSize   页大小
     * @return 卡片详情
     */
    public Map<String, Object> cardDetail(String cardId, String revisionId, String cursor,
                                          Integer pageSize) {
        Instant now = Instant.now(clock);
        int size = normalizePageSize(pageSize);
        ExploreCard card = cardRepository.findByCardId(cardId)
                .orElseThrow(() -> notFound("卡片不存在"));
        if (card.getStatus() != ExploreContentStatus.PUBLISHED) {
            throw notFound("卡片已下线");
        }
        ExploreCardRevision revision = cardRepository.findRevision(revisionId)
                .orElseThrow(() -> notFound("卡片修订不存在"));
        if (!cardId.equals(revision.getCardId())
                || revision.getStatus() != ExploreRevisionStatus.PUBLISHED) {
            throw notFound("卡片修订未发布");
        }
        Integer lastSortNo = null;
        if (StringUtils.hasText(cursor)) {
            ExploreCursor decoded = cursorCodec.decode(cursor);
            if (!cardId.equals(decoded.getReleaseId()) || !revisionId.equals(decoded.getComponentId())) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "游标与卡片修订不匹配");
            }
            lastSortNo = decoded.getSortNo();
        }
        List<ExploreCardItem> raw = cardRepository.listItemsAfter(revisionId, lastSortNo, size + 1);
        boolean hasMore = raw.size() > size;
        List<ExploreCardItem> pageItems = hasMore ? raw.subList(0, size) : raw;
        List<ExploreCardItem> visible = visibleCardItems(pageItems);
        String nextCursor = hasMore
                ? cursorCodec.encode(cardId, revisionId, raw.get(size - 1).getSortNo(), "card")
                : null;
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("cardId", card.getCardId());
        view.put("revisionId", revision.getRevisionId());
        view.put("name", revision.getName());
        view.put("summary", revision.getSummary());
        List<ExploreImage> allImages = cardRepository.findRevisionImages(revision.getRevisionId());
        if (allImages.isEmpty() && revision.getCover() != null) {
            allImages = List.of(revision.getCover());
        }
        List<ExploreImage> detailImages = ExploreCardGallery.detailImages(allImages);
        view.put("cover", imageView(ExploreCardGallery.cover(allImages)));
        view.put("images", detailImages.stream().map(this::imageView).toList());
        view.put("imageCount", detailImages.size());
        view.put("imageLayout", ExploreImageLayout.of(detailImages.size()));
        view.put("target", revision.getTarget() == null ? Map.of() : revision.getTarget().toView());
        view.put("items", visible.stream().map(ExploreCardItem::displayView).toList());
        view.put("hasMore", hasMore);
        if (nextCursor != null) {
            view.put("nextCursor", nextCursor);
        }
        return view;
    }

    private ExploreComponentView buildFeedComponent(ExploreComponentData data, int pageSize,
                                                    Instant now) {
        List<ExplorePageItem> raw = pageRepository.feedPage(data.getComponent().getComponentId(),
                null, null, pageSize + 1);
        boolean hasMore = raw.size() > pageSize;
        List<ExplorePageItem> pageItems = hasMore ? raw.subList(0, pageSize) : raw;
        List<ExplorePageItem> visible = visibleItems(pageItems, now);
        String nextCursor = hasMore
                ? cursorCodec.encode(data.getComponent().getPageId(),
                data.getComponent().getComponentId(), raw.get(pageSize - 1).getSortNo(),
                raw.get(pageSize - 1).getItemId())
                : null;
        return ExploreComponentView.builder()
                .type(data.getComponent().getComponentType().name())
                .componentId(data.getComponent().getComponentId())
                .sortNo(data.getComponent().getSortNo())
                .config(componentConfig(data.getComponent().getComponentType(),
                        data.getComponent().configView()))
                .items(new ArrayList<>(visible.stream().map(ExplorePageItem::displayView).toList()))
                .hasMore(hasMore)
                .nextCursor(nextCursor)
                .build();
    }

    private ExplorePageView pageView(ExploreChannel channel, ExplorePage page,
                                     List<ExploreComponentView> components, boolean preview) {
        return ExplorePageView.builder()
                .channelCode(channel.getChannelCode())
                .channelName(channel.getName())
                .releaseId(page.getPageId())
                .publishedAt(iso(page.getPublishedAt()))
                .preview(preview)
                .components(components)
                .build();
    }

    private ExploreChannel requireMobileChannel(String channelCode) {
        ExploreChannel channel = channelRepository.findByCode(channelCode)
                .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_PAGE_NOT_FOUND,
                        "频道不存在: " + channelCode));
        ExploreChannelRevision published = channelRepository.findCurrentPublishedRevision(channelCode)
                .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_PAGE_NOT_FOUND,
                        "频道尚无已发布配置: " + channelCode));
        if (published.getStatus() != ExploreChannelStatus.ENABLED) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_PAGE_NOT_FOUND, "频道未启用");
        }
        return channel.toBuilder()
                .name(published.getName())
                .sortNo(published.getSortNo())
                .status(published.getStatus())
                .currentRevisionId(published.getRevisionId())
                .build();
    }

    private ExplorePage requireCurrentPage(String channelCode, Instant now) {
        ExplorePage page = pageRepository.findCurrentPage(channelCode)
                .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_PAGE_NOT_FOUND,
                        "频道当前无有效页面"));
        if (page.getStatus() != ExplorePageStatus.PUBLISHED
                || (page.getEffectiveAt() != null && page.getEffectiveAt().isAfter(now))
                || (page.getExpireAt() != null && !page.getExpireAt().isAfter(now))) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_PAGE_NOT_FOUND, "频道当前无有效页面");
        }
        return page;
    }

    private List<ExplorePageItem> visibleItems(List<ExplorePageItem> items, Instant now) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        Set<String> articleIds = items.stream()
                .filter(item -> item.getItemType() == ExploreItemType.ARTICLE)
                .map(ExplorePageItem::getRefId).collect(Collectors.toSet());
        Set<String> cardIds = items.stream()
                .filter(item -> item.getItemType() == ExploreItemType.CARD)
                .map(ExplorePageItem::getRefId).collect(Collectors.toSet());
        Map<String, ExploreContentStatus> statuses = new HashMap<>();
        for (ExploreArticle article : articleRepository.findByIds(articleIds)) {
            statuses.put("ARTICLE:" + article.getArticleId(), article.getStatus());
        }
        for (ExploreCard card : cardRepository.findByIds(cardIds)) {
            statuses.put("CARD:" + card.getCardId(), card.getStatus());
        }
        return items.stream()
                .filter(item -> isInTimeRange(item, now))
                .filter(item -> statuses.get(item.getItemType().name() + ":" + item.getRefId())
                        == ExploreContentStatus.PUBLISHED)
                .collect(Collectors.toList());
    }

    private List<ExploreCardItem> visibleCardItems(List<ExploreCardItem> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        Set<String> articleIds = items.stream()
                .map(item -> String.valueOf(item.getDisplaySnapshot().get("articleId")))
                .collect(Collectors.toSet());
        Set<String> published = articleRepository.findByIds(articleIds).stream()
                .filter(article -> article.getStatus() == ExploreContentStatus.PUBLISHED)
                .map(ExploreArticle::getArticleId)
                .collect(Collectors.toSet());
        return items.stream()
                .filter(item -> published.contains(String.valueOf(item.getDisplaySnapshot().get("articleId"))))
                .collect(Collectors.toList());
    }

    private boolean isInTimeRange(ExplorePageItem item, Instant now) {
        if (item.getStartAt() != null && item.getStartAt().isAfter(now)) {
            return false;
        }
        return item.getEndAt() == null || item.getEndAt().isAfter(now);
    }

    private Map<String, Object> componentConfig(ExploreComponentType type, Map<String, Object> config) {
        Map<String, Object> view = new LinkedHashMap<>(config);
        if (type == ExploreComponentType.CARD_GRID) {
            view.putIfAbsent("style", "ADAPTIVE_GRID");
            if ("CAROUSEL".equals(view.get("style"))) {
                view.putIfAbsent("intervalSeconds", 5);
            } else if ("ADAPTIVE_GRID".equals(view.get("style"))) {
                view.putIfAbsent("columns", 4);
            }
        }
        return view;
    }

    private Map<String, Object> channelView(ExploreChannel channel) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("code", channel.getChannelCode());
        view.put("name", channel.getName());
        view.put("sortNo", channel.getSortNo());
        return view;
    }

    private Map<String, Object> imageView(ExploreImage image) {
        if (image == null || !StringUtils.hasText(image.getUrl())) {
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

    private int normalizePageSize(Integer pageSize) {
        int defaultValue = properties.getFeedPageSizeDefault();
        int max = properties.getFeedPageSizeMax();
        if (pageSize == null) {
            return defaultValue;
        }
        if (pageSize <= 0) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "pageSize 必须为正数");
        }
        return Math.min(pageSize, max);
    }

    private String iso(Instant value) {
        return value == null ? null : DateTimeFormatter.ISO_INSTANT.format(value);
    }

    private ExploreException notFound(String detail) {
        return new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND, detail);
    }
}
