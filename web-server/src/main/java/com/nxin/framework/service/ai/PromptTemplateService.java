package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.ai.AiPromptTemplate;
import com.nxin.framework.mapper.ai.AiPromptTemplateMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 提示词模板服务：从 DB 加载静态提示词模板，带内存缓存和版本追踪。
 */
@Slf4j
@Service
public class PromptTemplateService {

    @Autowired
    private AiPromptTemplateMapper templateMapper;

    /** 缓存：header 部分（sort_order < 50） */
    private volatile String cachedHeader;
    /** 缓存：footer 部分（sort_order >= 50） */
    private volatile String cachedFooter;
    /** 缓存：code → version 快照（用于日志追踪） */
    private volatile Map<String, Integer> cachedVersions;
    /** 缓存时间戳 */
    private volatile long cacheTime;
    /** 缓存有效期（毫秒），默认 5 分钟 */
    private static final long CACHE_TTL_MS = 5 * 60 * 1000L;

    /** 分界值：sort_order 小于此值归入 header，否则归入 footer */
    private static final int SPLIT_THRESHOLD = 50;

    /**
     * 获取静态提示词的头部（角色定义 + 格式规范等，sort_order < 50）。
     * 动态内容（组件列表、示例）应由调用方追加在此之后。
     */
    public String getHeaderPrompt() {
        refreshIfNeeded();
        return cachedHeader;
    }

    /**
     * 获取静态提示词的尾部（输出要求等，sort_order >= 50）。
     * 应在动态内容之后追加。
     */
    public String getFooterPrompt() {
        refreshIfNeeded();
        return cachedFooter;
    }

    /**
     * 获取当前生效的各模板版本号快照（code → version），用于记录到聊天日志。
     * 返回格式："system_role:1,mxgraph_format:1,output_requirements:1"
     */
    public String getVersionSnapshot() {
        refreshIfNeeded();
        return cachedVersions.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> e.getKey() + ":" + e.getValue())
                .collect(Collectors.joining(","));
    }

    /**
     * 手动刷新缓存（管理接口调用，或检测到模板变更后调用）
     */
    public void evictCache() {
        this.cacheTime = 0;
        log.info("提示词模板缓存已清除，下次请求将重新加载");
    }

    // ─── 内部方法 ─────────────────────────────────────────────────────

    private void refreshIfNeeded() {
        if (cachedHeader != null && System.currentTimeMillis() - cacheTime < CACHE_TTL_MS) {
            return;
        }
        synchronized (this) {
            // double-check
            if (cachedHeader != null && System.currentTimeMillis() - cacheTime < CACHE_TTL_MS) {
                return;
            }
            doLoad();
        }
    }

    private void doLoad() {
        List<AiPromptTemplate> templates = templateMapper.selectList(
                new LambdaQueryWrapper<AiPromptTemplate>()
                        .eq(AiPromptTemplate::getStatus, "1")
                        .orderByAsc(AiPromptTemplate::getSortOrder)
        );

        StringBuilder header = new StringBuilder();
        StringBuilder footer = new StringBuilder();
        Map<String, Integer> versions = new ConcurrentHashMap<>();

        for (AiPromptTemplate t : templates) {
            StringBuilder target = (t.getSortOrder() != null && t.getSortOrder() >= SPLIT_THRESHOLD)
                    ? footer : header;
            target.append(t.getContent());
            if (!t.getContent().endsWith("\n")) {
                target.append("\n");
            }
            versions.put(t.getCode(), t.getVersion());
        }

        cachedHeader = header.toString();
        cachedFooter = footer.toString();
        cachedVersions = versions;
        cacheTime = System.currentTimeMillis();

        log.info("提示词模板已加载：{} 个模板，版本快照 [{}]",
                templates.size(), getVersionSnapshotInternal(versions));
    }

    private String getVersionSnapshotInternal(Map<String, Integer> versions) {
        return versions.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> e.getKey() + ":v" + e.getValue())
                .collect(Collectors.joining(", "));
    }
}
