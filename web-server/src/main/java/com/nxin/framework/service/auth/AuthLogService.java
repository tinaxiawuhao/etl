package com.nxin.framework.service.auth;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nxin.framework.entity.auth.Log;
import com.nxin.framework.entity.auth.Privilege;
import com.nxin.framework.mapper.auth.LogMapper;
import com.nxin.framework.security.auth.LoginContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 * 权限操作日志 服务实现类
 * </p>
 *
 * @author jesse han
 * @since 2025-07-23
 */
@Service
public class AuthLogService extends ServiceImpl<LogMapper, Log> {

    @Autowired
    private LoginContext loginContext;

    public void save(Long userId, List<Privilege> privilegeList, String action) {
        List<Log> logs = new ArrayList<>();
        for (Privilege privilege : privilegeList) {
            Log log = new Log();
            log.setUserId(userId);
            log.setPrivilegeId(privilege.getId());
            log.setAction(action);
            log.setActionTime(LocalDateTime.now());
            log.setOperator(loginContext.currentUsername());
            logs.add(log);
        }
        this.saveBatch(logs);
    }
}
