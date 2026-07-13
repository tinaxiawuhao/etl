package com.nxin.framework.service.basic;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nxin.framework.entity.auth.User;
import com.nxin.framework.entity.basic.Datasource;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.basic.DatasourceMapper;
import com.nxin.framework.security.auth.LoginContext;
import com.nxin.framework.security.permission.PermissionService;
import com.nxin.framework.service.auth.ResourceService;
import com.nxin.framework.utils.JdbcUrlUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class DatasourceService extends ServiceImpl<DatasourceMapper, Datasource> {

    /** Redis 并发锁前缀，保存操作期间持有，防止同一 host:port:database 并发写入 */
    private static final String LOCK_KEY_PREFIX = "ds:lock:";
    private static final long LOCK_TTL_SECONDS = 30;

    @Autowired
    private ResourceService resourceService;
    @Autowired
    private LoginContext loginContext;
    @Autowired
    private PermissionService permissionService;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    public Datasource one(Long id) {
        LambdaQueryWrapper<Datasource> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Datasource::getId, id);
        queryWrapper.eq(Datasource::getStatus, Constant.ACTIVE);
        return getBaseMapper().selectOne(queryWrapper);
    }

    public IPage<Datasource> search(Long projectId, List<Long> datasourceIdList, String name, int pageNo, int pageSize) {
        Page<Datasource> page = new Page<>(pageNo, pageSize);
        if (datasourceIdList.isEmpty()) {
            return page;
        }
        LambdaQueryWrapper<Datasource> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(Datasource::getId, datasourceIdList);
        queryWrapper.eq(Datasource::getProjectId, projectId);
        queryWrapper.eq(Datasource::getStatus, Constant.ACTIVE);
        if (StringUtils.hasLength(name)) {
            queryWrapper.likeRight(Datasource::getName, name);
        }
        return getBaseMapper().selectPage(page, queryWrapper);
    }

    public List<Datasource> all(Long projectId) {
        LambdaQueryWrapper<Datasource> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Datasource::getStatus, Constant.ACTIVE);
        queryWrapper.eq(Datasource::getProjectId, projectId);
        return getBaseMapper().selectList(queryWrapper);
    }

    @Transactional
    public boolean save(Datasource datasource) {
        ConnectionIdentity identity = resolveIdentity(datasource);

        if (identity != null && StringUtils.hasLength(identity.host)) {
            String lockKey = LOCK_KEY_PREFIX + identity.toKey();
            // 1. 获取并发锁，防止同一连接信息并发写入
            Boolean acquired = stringRedisTemplate.opsForValue()
                    .setIfAbsent(lockKey, "1", LOCK_TTL_SECONDS, TimeUnit.SECONDS);
            if (Boolean.FALSE.equals(acquired)) {
                throw new IllegalStateException("该数据源正在被其他操作处理，请稍后重试");
            }
            try {
                // 2. 查数据库判断同 host:port:database 是否已存在
                checkDuplicate(datasource, identity);
                // 3. 执行保存
                return doSave(datasource);
            } finally {
                // 4. 无论成功失败，释放并发锁
                stringRedisTemplate.delete(lockKey);
            }
        }

        return doSave(datasource);
    }

    private boolean doSave(Datasource datasource) {
        int upsert;
        if (datasource.getId() != null) {
            Datasource persisted = one(datasource.getId());
            if (persisted == null) {
                throw new IllegalArgumentException("Datasource不存在或已删除");
            }
            BeanUtils.copyProperties(datasource, persisted, "version", "projectId", "status", "creator", "createTime");
            persisted.setModifier(loginContext.currentUsername());
            upsert = getBaseMapper().updateById(persisted);
        } else {
            datasource.setVersion(1);
            datasource.setStatus(Constant.ACTIVE);
            datasource.setCreator(loginContext.currentUsername());
            upsert = getBaseMapper().insert(datasource);
            User user = permissionService.currentUser();
            resourceService.registryBusinessResource(String.valueOf(datasource.getId()), datasource.getName(), Constant.RESOURCE_CATEGORY_DATASOURCE, user);
        }
        return upsert > 0;
    }

    /**
     * 查询数据库判断是否存在同 host:port:database 的生效数据源。
     * Generic 模式的连接信息存在 url 中无法用字段直接匹配，所以加载所有生效数据源逐一解析比对。
     */
    private void checkDuplicate(Datasource datasource, ConnectionIdentity identity) {
        List<Datasource> allActive = getBaseMapper().selectList(
                new LambdaQueryWrapper<Datasource>().eq(Datasource::getStatus, Constant.ACTIVE)
        );
        for (Datasource existing : allActive) {
            // 编辑场景排除自身
            if (datasource.getId() != null && datasource.getId().equals(existing.getId())) {
                continue;
            }
            ConnectionIdentity existingIdentity = resolveIdentity(existing);
            if (existingIdentity != null && identity.equals(existingIdentity)) {
                throw new IllegalStateException("数据源连接信息已存在，同 host:port:database 只能有一个");
            }
        }
    }

    /**
     * 从数据源配置解析出 host/port/database 标识
     */
    ConnectionIdentity resolveIdentity(Datasource ds) {
        if (Boolean.TRUE.equals(ds.getGeneric())) {
            if (!StringUtils.hasLength(ds.getUrl())) {
                return null;
            }
            Map<String, String> parsed = JdbcUrlUtils.parse(ds.getUrl());
            String host = parsed.get("host");
            String port = parsed.get("port");
            String database = parsed.get("database");
            if (!StringUtils.hasLength(host)) {
                return null;
            }
            return new ConnectionIdentity(host, port, database);
        } else {
            String host = ds.getHost();
            String port = ds.getPort() != null ? String.valueOf(ds.getPort()) : "";
            String database = ds.getSchemaName();
            if (!StringUtils.hasLength(host)) {
                return null;
            }
            return new ConnectionIdentity(host, port, database != null ? database : "");
        }
    }

    /**
     * 连接标识，用于唯一性判断
     */
    static class ConnectionIdentity {
        final String host;
        final String port;
        final String database;

        ConnectionIdentity(String host, String port, String database) {
            this.host = host;
            this.port = port != null ? port : "";
            this.database = database != null ? database : "";
        }

        String toKey() {
            return host + ":" + port + ":" + database;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            ConnectionIdentity that = (ConnectionIdentity) o;
            return host.equals(that.host) && port.equals(that.port) && database.equals(that.database);
        }

        @Override
        public int hashCode() {
            int result = host.hashCode();
            result = 31 * result + port.hashCode();
            result = 31 * result + database.hashCode();
            return result;
        }
    }
}
