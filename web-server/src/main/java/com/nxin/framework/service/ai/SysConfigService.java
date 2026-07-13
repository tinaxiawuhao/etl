package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.kettle.SysConfig;
import com.nxin.framework.mapper.kettle.SysConfigMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 系统配置服务：从 DB 加载配置项，带内存缓存。
 */
@Slf4j
@Service
public class SysConfigService {

    @Autowired
    private SysConfigMapper sysConfigMapper;

    /** 缓存：configKey → configValue */
    private volatile Map<String, String> cachedConfigs;
    private volatile long cacheTime;
    private static final long CACHE_TTL_MS = 5 * 60 * 1000L;

    /**
     * 获取单个配置值
     */
    public String get(String key) {
        refreshIfNeeded();
        return cachedConfigs.get(key);
    }

    /**
     * 获取所有配置
     */
    public List<SysConfig> listAll() {
        return sysConfigMapper.selectList(
                new LambdaQueryWrapper<SysConfig>()
                        .orderByAsc(SysConfig::getConfigKey)
        );
    }

    /**
     * 保存配置（有 id 更新，无 id 新增）
     */
    public SysConfig save(SysConfig config) {
        if (config.getId() != null) {
            sysConfigMapper.updateById(config);
        } else {
            sysConfigMapper.insert(config);
        }
        evictCache();
        return config;
    }

    /**
     * 删除配置
     */
    public void delete(Long id) {
        sysConfigMapper.deleteById(id);
        evictCache();
    }

    /**
     * AI 配置是否已完成（apiKey 非空）
     */
    public boolean isAiConfigured() {
        String apiKey = get("ai.model.api-key");
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * 手动刷新缓存
     */
    public void evictCache() {
        this.cacheTime = 0;
        log.info("系统配置缓存已清除");
    }

    // ─── 内部方法 ─────────────────────────────────────────────────────

    private void refreshIfNeeded() {
        if (cachedConfigs != null && System.currentTimeMillis() - cacheTime < CACHE_TTL_MS) {
            return;
        }
        synchronized (this) {
            if (cachedConfigs != null && System.currentTimeMillis() - cacheTime < CACHE_TTL_MS) {
                return;
            }
            doLoad();
        }
    }

    private void doLoad() {
        List<SysConfig> configs = sysConfigMapper.selectList(
                new LambdaQueryWrapper<SysConfig>()
                        .eq(SysConfig::getStatus, "1")
        );

        Map<String, String> map = new ConcurrentHashMap<>();
        for (SysConfig c : configs) {
            map.put(c.getConfigKey(), c.getConfigValue() != null ? c.getConfigValue() : "");
        }

        cachedConfigs = map;
        cacheTime = System.currentTimeMillis();
        log.info("系统配置已加载：{} 项", configs.size());
    }
}
