package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.HexSha256;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityCursor;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 社区信息流游标信封编解码器。
 * <p>
 * MKT-CMS-DSN-CR-007 §20.3 / D-022-3：社区侧游标（keyset）本身已保证 {@code latest} 零重复，
 * CMS 只在外层加一层信封，把游标绑定到 {@code releaseId + componentId}，防止跨组件、
 * 跨发布版本复用；信封格式为
 * {@code Base64URL(v1 \n COMMUNITY_FEED \n releaseId \n componentId \n innerCursor \n sha256(payload)[0:16])}。
 * <p>
 * 与 {@link ExploreCursorCodec} 刻意分开：文章流游标锚定 {@code sortNo + itemId}（发布版本物化条目），
 * 社区流游标锚定社区侧排序键，两者语义不同，禁止互相混用。
 *
 * @author hwyz_leo
 */
public class ExploreCommunityCursorCodec {

    private static final String VERSION = "v1";

    /**
     * 信封类型标记，避免与文章流游标互换使用
     */
    private static final String KIND = "COMMUNITY_FEED";

    private static final String SEPARATOR = "\n";

    private static final int PARTS = 6;

    private static final int CHECKSUM_LENGTH = 16;

    /**
     * 编码社区流游标信封
     *
     * @param releaseId   发布版本标识
     * @param componentId 社区信息流组件标识
     * @param innerCursor 社区侧不透明游标
     * @return 不透明游标
     */
    public String encode(String releaseId, String componentId, String innerCursor) {
        if (!StringUtils.hasText(innerCursor)) {
            throw invalid();
        }
        String payload = String.join(SEPARATOR, VERSION, KIND, releaseId, componentId, innerCursor);
        String checksum = HexSha256.ofUtf8(payload).substring(0, CHECKSUM_LENGTH);
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString((payload + SEPARATOR + checksum).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 解码并校验游标信封
     *
     * @param token 不透明游标
     * @return 信封内容
     */
    public ExploreCommunityCursor decode(String token) {
        if (!StringUtils.hasText(token)) {
            throw invalid();
        }
        String decoded;
        try {
            decoded = new String(Base64.getUrlDecoder().decode(token.trim()), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            throw invalid();
        }
        String[] parts = decoded.split(SEPARATOR, -1);
        if (parts.length != PARTS || !VERSION.equals(parts[0]) || !KIND.equals(parts[1])) {
            throw invalid();
        }
        String payload = String.join(SEPARATOR, parts[0], parts[1], parts[2], parts[3], parts[4]);
        String expected = HexSha256.ofUtf8(payload).substring(0, CHECKSUM_LENGTH);
        if (!expected.equals(parts[5])) {
            throw invalid();
        }
        if (!StringUtils.hasText(parts[2]) || !StringUtils.hasText(parts[3])
                || !StringUtils.hasText(parts[4])) {
            throw invalid();
        }
        return new ExploreCommunityCursor(parts[2], parts[3], parts[4]);
    }

    private ExploreException invalid() {
        return new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "社区信息流游标格式非法");
    }
}
