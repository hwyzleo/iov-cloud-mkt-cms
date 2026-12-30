package net.hwyz.iov.cloud.mkt.cms.service.domain.repository;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationLog;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationSearchCriteria;

import java.util.List;

/**
 * App 版本管理操作留痕仓储（只追加、只读查询，不提供修改/删除）。
 *
 * @author hwyz_leo
 */
public interface AppVersionOperationLogRepository {

    /**
     * 写入操作留痕（成功操作与业务同事务）
     *
     * @param log 操作记录
     */
    void insert(AppVersionOperationLog log);

    /**
     * 操作记录检索（数据库物理分页由调用方 PageHelper 控制）
     *
     * @param criteria 检索条件
     * @return 操作记录列表（按 operated_at DESC, id DESC）
     */
    List<AppVersionOperationLog> search(AppVersionOperationSearchCriteria criteria);
}
