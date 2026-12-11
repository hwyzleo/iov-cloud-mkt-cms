package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExploreGuard;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchActivityItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchCommunityResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchGroupItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPostItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchTopicItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchUserItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreCommunitySearchGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreUserSearchGateway;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ExploreProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 探索页聚合搜索应用服务。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.2～§25.1.5 / D-031：
 * <ul>
 *   <li>keyword trim 后 1~64，page 从 0 开始，size 缺省 10、上限 50，非法一律 105009；</li>
 *   <li>三数据源（mkt-comm 帖子/话题/群组、sec-ciam 用户、CMS 活动）并行装配，单域超时兜底；</li>
 *   <li>单域失败/超时/降级 → {@code items=[] + unavailable=true}，整体 HTTP 200（AC-133）；</li>
 *   <li>不承诺全局 total、不做跨域混合排序（AC-129）；不落库、不缓存（INV-040）。</li>
 * </ul>
 * 日志不回显关键词原文（AC-139 / O-028）。
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
public class ExploreSearchAppService {

    /**
     * 响应域键（固定顺序：与设计契约一致）
     */
    public static final String DOMAIN_POSTS = "posts";
    public static final String DOMAIN_USERS = "users";
    public static final String DOMAIN_TOPICS = "topics";
    public static final String DOMAIN_GROUPS = "groups";
    public static final String DOMAIN_ACTIVITIES = "activities";

    private final ExploreCommunitySearchGateway communitySearchGateway;

    private final ExploreUserSearchGateway userSearchGateway;

    private final ExploreActivitySearchService activitySearchService;

    private final ExploreProperties properties;

    private final ExecutorService executor;

    public ExploreSearchAppService(ExploreCommunitySearchGateway communitySearchGateway,
                                   ExploreUserSearchGateway userSearchGateway,
                                   ExploreActivitySearchService activitySearchService,
                                   ExploreProperties properties,
                                   @Qualifier("exploreSearchExecutor") ExecutorService executor) {
        this.communitySearchGateway = communitySearchGateway;
        this.userSearchGateway = userSearchGateway;
        this.activitySearchService = activitySearchService;
        this.properties = properties;
        this.executor = executor;
    }

    /**
     * 聚合搜索（分域独立分页）
     *
     * @param keyword        关键词（必填，trim 后 1~64）
     * @param postsPage      帖子域页码（可空，缺省 0）
     * @param postsSize      帖子域页大小（可空，缺省 10，上限 50）
     * @param usersPage      用户域页码（可空）
     * @param usersSize      用户域页大小（可空）
     * @param topicsPage     话题域页码（可空）
     * @param topicsSize     话题域页大小（可空）
     * @param groupsPage     群组域页码（可空）
     * @param groupsSize     群组域页大小（可空）
     * @param activitiesPage 活动域页码（可空）
     * @param activitiesSize 活动域页大小（可空）
     * @param viewer         登录态 userId（可空；仅用于帖子域双向拉黑排除，不参与个性化）
     * @return 五域聚合结果
     */
    public Map<String, Object> search(String keyword,
                                      Integer postsPage, Integer postsSize,
                                      Integer usersPage, Integer usersSize,
                                      Integer topicsPage, Integer topicsSize,
                                      Integer groupsPage, Integer groupsSize,
                                      Integer activitiesPage, Integer activitiesSize,
                                      String viewer) {
        ExploreProperties.Search config = properties.getSearch();
        String keywordValue = ExploreGuard.requireText(keyword, "keyword", config.getKeywordMaxLength());
        int postsPageValue = normalizePage(postsPage, "postsPage");
        int postsSizeValue = normalizeSize(postsSize, "postsSize");
        int usersPageValue = normalizePage(usersPage, "usersPage");
        int usersSizeValue = normalizeSize(usersSize, "usersSize");
        int topicsPageValue = normalizePage(topicsPage, "topicsPage");
        int topicsSizeValue = normalizeSize(topicsSize, "topicsSize");
        int groupsPageValue = normalizePage(groupsPage, "groupsPage");
        int groupsSizeValue = normalizeSize(groupsSize, "groupsSize");
        int activitiesPageValue = normalizePage(activitiesPage, "activitiesPage");
        int activitiesSizeValue = normalizeSize(activitiesSize, "activitiesSize");

        CompletableFuture<ExploreSearchCommunityResult> communityFuture = guarded(DOMAIN_POSTS,
                () -> communitySearchGateway.search(keywordValue, viewer,
                        postsPageValue, postsSizeValue, topicsPageValue, topicsSizeValue,
                        groupsPageValue, groupsSizeValue));
        CompletableFuture<ExploreSearchPage<ExploreSearchUserItem>> usersFuture = guarded(DOMAIN_USERS,
                () -> userSearchGateway.search(keywordValue, usersPageValue, usersSizeValue));
        CompletableFuture<ExploreSearchPage<ExploreSearchActivityItem>> activitiesFuture = guarded(DOMAIN_ACTIVITIES,
                () -> activitySearchService.search(keywordValue, activitiesPageValue, activitiesSizeValue));

        ExploreSearchCommunityResult community = communityFuture.join();
        ExploreSearchPage<ExploreSearchUserItem> users = usersFuture.join();
        ExploreSearchPage<ExploreSearchActivityItem> activities = activitiesFuture.join();

        Map<String, Object> view = new LinkedHashMap<>();
        view.put("keyword", keywordValue);
        view.put(DOMAIN_POSTS, page(community == null ? null : community.getPosts(),
                postsPageValue, postsSizeValue));
        view.put(DOMAIN_USERS, page(users, usersPageValue, usersSizeValue));
        view.put(DOMAIN_TOPICS, page(community == null ? null : community.getTopics(),
                topicsPageValue, topicsSizeValue));
        view.put(DOMAIN_GROUPS, page(community == null ? null : community.getGroups(),
                groupsPageValue, groupsSizeValue));
        view.put(DOMAIN_ACTIVITIES, page(activities, activitiesPageValue, activitiesSizeValue));
        return view;
    }

    /**
     * 页码校验（缺省 0，负值非法）
     *
     * @param value 页码
     * @param field 字段名
     * @return 页码
     */
    private int normalizePage(Integer value, String field) {
        if (value == null) {
            return 0;
        }
        if (value < 0) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, field + " 不能小于 0");
        }
        return value;
    }

    /**
     * 页大小校验（缺省 10，1~50）
     *
     * @param value 页大小
     * @param field 字段名
     * @return 页大小
     */
    private int normalizeSize(Integer value, String field) {
        int defaultSize = properties.getSearch().getPageSizeDefault();
        int maxSize = properties.getSearch().getPageSizeMax();
        if (value == null) {
            return defaultSize;
        }
        if (value <= 0 || value > maxSize) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                    field + " 必须在 1~" + maxSize + " 之间");
        }
        return value;
    }

    /**
     * 并行装配单域（超时/异常统一归一为 null → 该域 unavailable）
     *
     * @param domain   域标识（仅用于日志）
     * @param supplier 域调用
     * @param <T>      域结果类型
     * @return 异步结果
     */
    private <T> CompletableFuture<T> guarded(String domain, Supplier<T> supplier) {
        long timeout = properties.getSearch().getDomainTimeoutMs();
        return CompletableFuture.supplyAsync(supplier, executor)
                .orTimeout(timeout, TimeUnit.MILLISECONDS)
                .exceptionally(exception -> {
                    log.warn("探索页聚合搜索域装配失败，按不可用降级: domain={}, cause={}",
                            domain, rootMessage(exception));
                    return null;
                });
    }

    private <T> ExploreSearchPage<T> page(ExploreSearchPage<T> source, int page, int size) {
        return source == null ? ExploreSearchPage.unavailable(page, size)
                : ExploreSearchPage.of(source.getItems(), source.getTotal(), page, size);
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current.getClass().getSimpleName() + ": " + current.getMessage();
    }
}
