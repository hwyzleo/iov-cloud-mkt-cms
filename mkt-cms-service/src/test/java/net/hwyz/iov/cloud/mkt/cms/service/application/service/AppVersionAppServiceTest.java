package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionActionCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionCreateCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionPolicySaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionUpdateCmd;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionObjectType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionUpdateType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersion;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationLog;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionPolicy;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionOperationLogRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionPolicyRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.AppVersionRules;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DuplicateKeyException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * App 版本管理应用服务测试（MKT-CMS-DSN-CR-017 §6 / §9 / §11）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("App版本管理服务 - 状态机/策略/乐观锁/日志")
class AppVersionAppServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");
    private static final String OPERATOR = "tester";
    private static final String VERSION_ID = "av_1";

    @Mock
    private AppVersionRepository versionRepository;
    @Mock
    private AppVersionPolicyRepository policyRepository;
    @Mock
    private AppVersionOperationLogRepository logRepository;

    private final AppVersionRules rules = new AppVersionRules(
            Set.of("IOS:APP_STORE"), Set.of("apps.apple.com", "itunes.apple.com"));

    private AppVersionAppService service;

    @BeforeEach
    void setUp() {
        service = new AppVersionAppService(versionRepository, policyRepository, logRepository,
                rules, Clock.fixed(NOW, ZoneOffset.UTC));
        when(versionRepository.update(any(), anyInt())).thenReturn(1);
        when(policyRepository.update(any(), anyInt())).thenReturn(1);
    }

    @Test
    @DisplayName("新增版本：初始 DRAFT/未确认/锁0，写 CREATE 日志与完整 after 快照")
    void createSuccess() {
        when(versionRepository.findByUniqueKey("IOS", "APP_STORE", "1.0.0"))
                .thenReturn(Optional.empty());
        AppVersion created = service.create(createCmd());
        assertEquals(AppVersionStatus.DRAFT, created.getStatus());
        assertFalse(created.isChannelConfirmed());
        assertEquals(0, created.getLockVersion());
        assertEquals(AppVersionUpdateType.OPTIONAL, created.getUpdateType());
        assertTrue(created.getVersionId().startsWith("av_"));
        assertEquals("修复已知问题", created.getReleaseNotes().get("zh-CN"));
        assertEquals(NOW, created.getCreateTime());
        verify(versionRepository).insert(created);

        AppVersionOperationLog log = captureLog();
        assertEquals(AppVersionObjectType.APP_VERSION, log.getObjectType());
        assertEquals(created.getVersionId(), log.getObjectId());
        assertEquals(AppVersionAction.CREATE, log.getAction());
        assertEquals(OPERATOR, log.getOperator());
        assertEquals(NOW, log.getOperatedAt());
        assertNull(log.getBeforeStatus());
        assertEquals("DRAFT", log.getAfterStatus());
        assertNull(log.getBeforeSnapshot());
        assertTrue(log.getAfterSnapshot().contains("\"versionName\":\"1.0.0\""));
        assertTrue(log.getAfterSnapshot().contains("\"status\":\"DRAFT\""));
        assertFalse(log.getAfterSnapshot().contains("password"));
    }

    @Test
    @DisplayName("新增版本：唯一键重复 105035、DB 唯一冲突 105035，参数非法 105031")
    void createConflictsAndValidation() {
        when(versionRepository.findByUniqueKey("IOS", "APP_STORE", "1.0.0"))
                .thenReturn(Optional.of(version(1, "1.0.0", AppVersionStatus.DRAFT, AppVersionUpdateType.OPTIONAL, false, 0)));
        assertCode(AppVersionErrorCode.APP_VERSION_STATE_CONFLICT, () -> service.create(createCmd()));
        verify(versionRepository, never()).insert(any());

        when(versionRepository.findByUniqueKey(anyString(), anyString(), anyString()))
                .thenReturn(Optional.empty());
        org.mockito.Mockito.doThrow(new DuplicateKeyException("dup"))
                .when(versionRepository).insert(any());
        assertCode(AppVersionErrorCode.APP_VERSION_STATE_CONFLICT, () -> service.create(createCmd()));

        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.create(createCmd().toBuilder().platform("ANDROID").build()));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.create(createCmd().toBuilder().versionName("1.0").build()));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.create(createCmd().toBuilder().updateType("MUST").build()));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.create(createCmd().toBuilder().releaseNotes(Map.of("en", "x")).build()));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.create(createCmd().toBuilder().storeUrl("http://apps.apple.com/app/id1").build()));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.create(createCmd().toBuilder().operator(" ").build()));
    }

    @Test
    @DisplayName("编辑版本：不可变字段校验、乐观锁、PUBLISHED FORCE 未确认 105033、EDIT 前后快照")
    void updateMatrix() {
        AppVersion draft = version(1, "1.0.0", AppVersionStatus.DRAFT, AppVersionUpdateType.OPTIONAL, false, 2);
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(draft));
        AppVersionUpdateCmd cmd = updateCmd(2);
        AppVersion updated = service.update(VERSION_ID, cmd);
        assertEquals(3, updated.getLockVersion());
        assertEquals("101", updated.getBuildNumber());
        assertEquals(AppVersionUpdateType.FORCE, updated.getUpdateType());
        verify(versionRepository).update(updated, 2);
        AppVersionOperationLog log = captureLog();
        assertEquals(AppVersionAction.EDIT, log.getAction());
        assertEquals("DRAFT", log.getBeforeStatus());
        assertEquals("DRAFT", log.getAfterStatus());
        assertNotNull(log.getBeforeSnapshot());
        assertTrue(log.getAfterSnapshot().contains("\"lockVersion\":3"));

        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.update(VERSION_ID, updateCmd(2).toBuilder().platform("ANDROID").build()));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.update(VERSION_ID, updateCmd(2).toBuilder().channel("OTHER").build()));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.update(VERSION_ID, updateCmd(2).toBuilder().versionName("2.0.0").build()));
        assertCode(AppVersionErrorCode.APP_VERSION_CONFLICT,
                () -> service.update(VERSION_ID, updateCmd(1)));
        assertEquals("1.0.0", service.update(VERSION_ID,
                updateCmd(2).toBuilder().versionName(null).build()).getVersionName());
        assertEquals("1.0.0", service.update(VERSION_ID,
                updateCmd(2).toBuilder().platform("IOS").versionName("1.0.0").build()).getVersionName());

        AppVersion published = version(1, "1.2.0", AppVersionStatus.PUBLISHED, AppVersionUpdateType.OPTIONAL, false, 4);
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(published));
        assertCode(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                () -> service.update(VERSION_ID, updateCmd(4)));
        when(versionRepository.update(any(), anyInt())).thenReturn(0);
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(draft));
        assertCode(AppVersionErrorCode.APP_VERSION_CONFLICT,
                () -> service.update(VERSION_ID, updateCmd(2)));
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.empty());
        assertCode(AppVersionErrorCode.APP_VERSION_NOT_FOUND,
                () -> service.update(VERSION_ID, updateCmd(2)));
    }

    @Test
    @DisplayName("确认渠道：写 CONFIRM_CHANNEL 日志；已确认且锁一致时幂等不重复写日志")
    void confirmChannelIdempotent() {
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(
                version(1, "1.0.0", AppVersionStatus.DRAFT, AppVersionUpdateType.OPTIONAL, false, 1)));
        AppVersion confirmed = service.confirmChannel(VERSION_ID, actionCmd(1));
        assertTrue(confirmed.isChannelConfirmed());
        assertEquals(OPERATOR, confirmed.getChannelConfirmedBy());
        assertEquals(NOW, confirmed.getChannelConfirmedAt());
        assertEquals(2, confirmed.getLockVersion());
        AppVersionOperationLog log = captureLog();
        assertEquals(AppVersionAction.CONFIRM_CHANNEL, log.getAction());
        assertEquals("DRAFT", log.getBeforeStatus());
        assertEquals("DRAFT", log.getAfterStatus());
        assertTrue(log.getBeforeSnapshot().contains("\"channelConfirmed\":false"));
        assertTrue(log.getAfterSnapshot().contains("\"channelConfirmed\":true"));

        org.mockito.Mockito.doThrow(new AssertionError("幂等不应重复写日志"))
                .when(logRepository).insert(any());
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(
                version(1, "1.0.0", AppVersionStatus.PUBLISHED, AppVersionUpdateType.FORCE, true, 5)));
        AppVersion same = service.confirmChannel(VERSION_ID, actionCmd(5));
        assertTrue(same.isChannelConfirmed());
        assertEquals(5, same.getLockVersion());

        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(
                version(1, "1.0.0", AppVersionStatus.DRAFT, AppVersionUpdateType.OPTIONAL, false, 3)));
        assertCode(AppVersionErrorCode.APP_VERSION_CONFLICT,
                () -> service.confirmChannel(VERSION_ID, actionCmd(2)));
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.empty());
        assertCode(AppVersionErrorCode.APP_VERSION_NOT_FOUND,
                () -> service.confirmChannel(VERSION_ID, actionCmd(2)));
    }

    @Test
    @DisplayName("发布：DRAFT/DISABLED→PUBLISHED；FORCE未确认/强制策略期间未确认 105033；重复发布 105035")
    void publishMatrix() {
        when(policyRepository.findForUpdate("IOS", "APP_STORE")).thenReturn(Optional.empty());
        AppVersion draft = version(1, "1.0.0", AppVersionStatus.DRAFT, AppVersionUpdateType.OPTIONAL, true, 2);
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(draft));
        AppVersion published = service.publish(VERSION_ID, actionCmd(2));
        assertEquals(AppVersionStatus.PUBLISHED, published.getStatus());
        assertEquals(OPERATOR, published.getPublishedBy());
        assertEquals(NOW, published.getPublishedAt());
        assertEquals(3, published.getLockVersion());
        AppVersionOperationLog log = captureLog();
        assertEquals(AppVersionAction.PUBLISH, log.getAction());
        assertEquals("DRAFT", log.getBeforeStatus());
        assertEquals("PUBLISHED", log.getAfterStatus());

        AppVersion disabled = version(1, "1.1.0", AppVersionStatus.DISABLED, AppVersionUpdateType.OPTIONAL, true, 6)
                .toBuilder().disabledBy("old").disabledAt(NOW.minusSeconds(10)).build();
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(disabled));
        AppVersion republished = service.publish(VERSION_ID, actionCmd(6));
        assertEquals(AppVersionStatus.PUBLISHED, republished.getStatus());
        assertNull(republished.getDisabledBy());
        assertNull(republished.getDisabledAt());

        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(
                version(1, "1.2.0", AppVersionStatus.PUBLISHED, AppVersionUpdateType.OPTIONAL, true, 3)));
        assertCode(AppVersionErrorCode.APP_VERSION_STATE_CONFLICT,
                () -> service.publish(VERSION_ID, actionCmd(3)));

        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(
                version(1, "1.3.0", AppVersionStatus.DRAFT, AppVersionUpdateType.FORCE, false, 1)));
        assertCode(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                () -> service.publish(VERSION_ID, actionCmd(1)));

        AppVersionPolicy activePolicy = AppVersionPolicy.builder()
                .policyId("ap_1").platform("IOS").channel("APP_STORE")
                .minSupportedVersion("1.0.0").enabled(true).lockVersion(0).build();
        when(policyRepository.findForUpdate("IOS", "APP_STORE")).thenReturn(Optional.of(activePolicy));
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(
                version(1, "1.4.0", AppVersionStatus.DRAFT, AppVersionUpdateType.OPTIONAL, false, 1)));
        assertCode(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                () -> service.publish(VERSION_ID, actionCmd(1)));

        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(draft));
        assertCode(AppVersionErrorCode.APP_VERSION_CONFLICT,
                () -> service.publish(VERSION_ID, actionCmd(1)));
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.empty());
        assertCode(AppVersionErrorCode.APP_VERSION_NOT_FOUND,
                () -> service.publish(VERSION_ID, actionCmd(1)));
    }

    @Test
    @DisplayName("停用：仅 PUBLISHED→DISABLED，写 DISABLE 日志，非发布状态 105035")
    void disableMatrix() {
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(
                version(1, "1.0.0", AppVersionStatus.PUBLISHED, AppVersionUpdateType.OPTIONAL, true, 2)));
        AppVersion disabled = service.disable(VERSION_ID, actionCmd(2));
        assertEquals(AppVersionStatus.DISABLED, disabled.getStatus());
        assertEquals(OPERATOR, disabled.getDisabledBy());
        assertEquals(NOW, disabled.getDisabledAt());
        assertEquals(3, disabled.getLockVersion());
        AppVersionOperationLog log = captureLog();
        assertEquals(AppVersionAction.DISABLE, log.getAction());
        assertEquals("PUBLISHED", log.getBeforeStatus());
        assertEquals("DISABLED", log.getAfterStatus());

        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(
                version(1, "1.0.0", AppVersionStatus.DRAFT, AppVersionUpdateType.OPTIONAL, true, 0)));
        assertCode(AppVersionErrorCode.APP_VERSION_STATE_CONFLICT,
                () -> service.disable(VERSION_ID, actionCmd(0)));
        when(versionRepository.findForUpdate(VERSION_ID)).thenReturn(Optional.of(
                version(1, "1.0.0", AppVersionStatus.PUBLISHED, AppVersionUpdateType.OPTIONAL, true, 2)));
        assertCode(AppVersionErrorCode.APP_VERSION_CONFLICT,
                () -> service.disable(VERSION_ID, actionCmd(1)));
    }

    @Test
    @DisplayName("策略读取：校验平台渠道；无记录返回空 Optional")
    void policyRead() {
        when(policyRepository.find("IOS", "APP_STORE")).thenReturn(Optional.empty());
        assertTrue(service.getPolicy("IOS", "APP_STORE").isEmpty());
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.getPolicy("ANDROID", "APP_STORE"));
    }

    @Test
    @DisplayName("策略保存：新建 lockVersion 必须0；启用必须存在最高已发布版本且>=最低版本并已确认")
    void policySaveNew() {
        when(policyRepository.findForUpdate("IOS", "APP_STORE")).thenReturn(Optional.empty());
        AppVersionPolicy created = service.savePolicy("IOS", "APP_STORE",
                policyCmd("1.1.0", false, 0));
        assertTrue(created.getPolicyId().startsWith("ap_"));
        assertFalse(created.isEnabled());
        assertEquals("1.1.0", created.getMinSupportedVersion());
        assertEquals(0, created.getLockVersion());
        AppVersionOperationLog log = captureLog();
        assertEquals(AppVersionObjectType.POLICY, log.getObjectType());
        assertEquals(AppVersionAction.POLICY_UPDATE, log.getAction());
        assertEquals("ABSENT", log.getBeforeStatus());
        assertEquals("DISABLED", log.getAfterStatus());
        assertNull(log.getBeforeSnapshot());
        assertTrue(log.getAfterSnapshot().contains("\"minSupportedVersion\":\"1.1.0\""));

        assertCode(AppVersionErrorCode.APP_VERSION_CONFLICT,
                () -> service.savePolicy("IOS", "APP_STORE", policyCmd("1.1.0", false, 1)));
        assertCode(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                () -> service.savePolicy("IOS", "APP_STORE", policyCmd("1.1.0", true, 0)));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.savePolicy("IOS", "APP_STORE", policyCmd("1.1", false, 0)));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.savePolicy("IOS", "APP_STORE", policyCmd("1.1.0", null, 0)));

        when(versionRepository.findPublishedForUpdate("IOS", "APP_STORE")).thenReturn(List.of());
        assertCode(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                () -> service.savePolicy("IOS", "APP_STORE", policyCmd("1.0.0", true, 0)));

        AppVersion lower = version(1, "1.0.0", AppVersionStatus.PUBLISHED, AppVersionUpdateType.OPTIONAL, true, 1);
        when(versionRepository.findPublishedForUpdate("IOS", "APP_STORE")).thenReturn(List.of(lower));
        assertCode(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                () -> service.savePolicy("IOS", "APP_STORE", policyCmd("1.1.0", true, 0)));

        AppVersion highest = version(1, "1.2.0", AppVersionStatus.PUBLISHED, AppVersionUpdateType.OPTIONAL, false, 1);
        when(versionRepository.findPublishedForUpdate("IOS", "APP_STORE"))
                .thenReturn(List.of(lower, highest));
        assertCode(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                () -> service.savePolicy("IOS", "APP_STORE", policyCmd("1.1.0", true, 0)));

        AppVersion confirmedHighest = highest.toBuilder().channelConfirmed(true).build();
        when(versionRepository.findPublishedForUpdate("IOS", "APP_STORE"))
                .thenReturn(List.of(lower, confirmedHighest));
        AppVersionPolicy enabled = service.savePolicy("IOS", "APP_STORE",
                policyCmd("1.1.0", true, 0));
        assertTrue(enabled.isEnabled());
        verify(policyRepository, org.mockito.Mockito.atLeastOnce()).insert(any());
    }

    @Test
    @DisplayName("策略更新：乐观锁 105034，状态快照含前后 ENABLED/DISABLED")
    void policyUpdate() {
        AppVersionPolicy existing = AppVersionPolicy.builder()
                .policyId("ap_1").platform("IOS").channel("APP_STORE")
                .minSupportedVersion("1.0.0").enabled(true).lockVersion(2).build();
        when(policyRepository.findForUpdate("IOS", "APP_STORE")).thenReturn(Optional.of(existing));
        AppVersionPolicy updated = service.savePolicy("IOS", "APP_STORE",
                policyCmd("1.2.0", false, 2));
        assertEquals(3, updated.getLockVersion());
        assertFalse(updated.isEnabled());
        assertEquals("1.2.0", updated.getMinSupportedVersion());
        AppVersionOperationLog log = captureLog();
        assertEquals("ENABLED", log.getBeforeStatus());
        assertEquals("DISABLED", log.getAfterStatus());
        assertTrue(log.getBeforeSnapshot().contains("\"enabled\":true"));
        assertTrue(log.getAfterSnapshot().contains("\"enabled\":false"));

        assertCode(AppVersionErrorCode.APP_VERSION_CONFLICT,
                () -> service.savePolicy("IOS", "APP_STORE", policyCmd("1.2.0", false, 1)));
        when(policyRepository.update(any(), anyInt())).thenReturn(0);
        assertCode(AppVersionErrorCode.APP_VERSION_CONFLICT,
                () -> service.savePolicy("IOS", "APP_STORE", policyCmd("1.2.0", false, 2)));
    }

    @Test
    @DisplayName("操作记录检索：过滤字段规范化，时间倒置 105031，分页由调用方控制")
    void operationLogs() {
        when(logRepository.search(any())).thenReturn(List.of());
        service.operationLogs(AppVersionOperationSearchCriteria.builder()
                .objectType(AppVersionObjectType.APP_VERSION).objectId(" av_1 ")
                .action(AppVersionAction.PUBLISH).operator(" tester ").startTime(NOW.minusSeconds(5))
                .endTime(NOW).build());
        ArgumentCaptor<AppVersionOperationSearchCriteria> captor =
                ArgumentCaptor.forClass(AppVersionOperationSearchCriteria.class);
        verify(logRepository).search(captor.capture());
        assertEquals("av_1", captor.getValue().getObjectId());
        assertEquals("tester", captor.getValue().getOperator());
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.operationLogs(AppVersionOperationSearchCriteria.builder()
                        .startTime(NOW).endTime(NOW.minusSeconds(1)).build()));
    }

    @Test
    @DisplayName("元数据下发平台/渠道/枚举/版本号正则/白名单/上限")
    void metadataAndSearchValidation() {
        Map<String, Object> metadata = service.metadata();
        assertEquals(List.of("IOS"), metadata.get("platforms"));
        assertEquals(List.of("OPTIONAL", "FORCE"), metadata.get("updateTypes"));
        assertEquals(List.of("DRAFT", "PUBLISHED", "DISABLED"), metadata.get("statuses"));
        assertEquals(AppVersionRules.VERSION_NAME_PATTERN, metadata.get("versionNamePattern"));
        assertEquals(List.of("zh-CN"), metadata.get("releaseNotesLocales"));
        assertEquals(List.of("apps.apple.com", "itunes.apple.com"), metadata.get("storeUrlAllowedHosts"));
        @SuppressWarnings("unchecked")
        Map<String, Object> limits = (Map<String, Object>) metadata.get("limits");
        assertEquals(2000, limits.get("releaseNotesMaxLength"));
        assertEquals(64, limits.get("buildNumberMaxLength"));
        assertEquals(4096, limits.get("extMaxBytes"));

        when(versionRepository.search(any())).thenReturn(List.of());
        service.search(AppVersionSearchCriteria.builder().platform("IOS").channel("APP_STORE")
                .status("PUBLISHED").keyword(" 1.0 ").build());
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.search(AppVersionSearchCriteria.builder().platform("ANDROID").build()));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.search(AppVersionSearchCriteria.builder().status("UNKNOWN").build()));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> service.search(AppVersionSearchCriteria.builder().keyword("a".repeat(65)).build()));
    }

    private AppVersionOperationLog captureLog() {
        ArgumentCaptor<AppVersionOperationLog> captor = ArgumentCaptor.forClass(AppVersionOperationLog.class);
        verify(logRepository).insert(captor.capture());
        return captor.getValue();
    }

    private AppVersionCreateCmd createCmd() {
        Map<String, Object> notes = new LinkedHashMap<>();
        notes.put("zh-CN", "修复已知问题");
        return AppVersionCreateCmd.builder()
                .platform("IOS").channel("APP_STORE").versionName("1.0.0")
                .buildNumber("100").updateType("OPTIONAL").releaseNotes(notes)
                .storeUrl("https://apps.apple.com/app/id123456789")
                .ext(Map.of("key", "value"))
                .operator(OPERATOR)
                .build();
    }

    private AppVersionUpdateCmd updateCmd(int lockVersion) {
        Map<String, Object> notes = new LinkedHashMap<>();
        notes.put("zh-CN", "新版本说明");
        return AppVersionUpdateCmd.builder()
                .lockVersion(lockVersion).buildNumber("101").updateType("FORCE")
                .releaseNotes(notes).storeUrl("https://itunes.apple.com/app/id123456789")
                .ext(null).operator(OPERATOR).build();
    }

    private AppVersionActionCmd actionCmd(int lockVersion) {
        return AppVersionActionCmd.builder().lockVersion(lockVersion).operator(OPERATOR).build();
    }

    private AppVersionPolicySaveCmd policyCmd(String min, Boolean enabled, int lockVersion) {
        return AppVersionPolicySaveCmd.builder()
                .minSupportedVersion(min).enabled(enabled).lockVersion(lockVersion)
                .operator(OPERATOR).build();
    }

    private AppVersion version(long id, String name, AppVersionStatus status,
                               AppVersionUpdateType updateType, boolean channelConfirmed, int lockVersion) {
        Map<String, String> notes = new LinkedHashMap<>();
        notes.put("zh-CN", "说明");
        return AppVersion.builder()
                .id(id).versionId(VERSION_ID).platform("IOS").channel("APP_STORE")
                .versionName(name).buildNumber("100").releaseNotes(notes)
                .storeUrl("https://apps.apple.com/app/id123456789").updateType(updateType)
                .channelConfirmed(channelConfirmed).status(status).lockVersion(lockVersion)
                .createBy(OPERATOR).createTime(NOW).modifyBy(OPERATOR).modifyTime(NOW).build();
    }

    private void assertCode(AppVersionErrorCode expected, Runnable action) {
        AppVersionException exception = assertThrows(AppVersionException.class, action::run);
        assertEquals(expected.getCode(), exception.getErrorCode().getCode());
    }
}
