package com.nxin.framework.controller.ai;

import com.nxin.framework.entity.kettle.SysConfig;
import com.nxin.framework.service.ai.AiModelClient;
import com.nxin.framework.service.ai.EmbeddingClient;
import com.nxin.framework.service.ai.SysConfigService;
import com.nxin.framework.util.ApiResponses;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 系统配置中心管理接口
 */
@RestController
@RequestMapping("/sys/configs")

public class SysConfigController {

    @Autowired
    private SysConfigService sysConfigService;
    @Autowired
    private AiModelClient aiModelClient;
    @Autowired
    private EmbeddingClient embeddingClient;

    /** 查询配置列表 */
    @GetMapping
    @SaCheckPermission(value = {"ROOT", "CONFIG"}, mode = SaMode.OR)
    public ResponseEntity<?> list() {
        List<SysConfig> configs = sysConfigService.listAll();
        return ApiResponses.ok(configs);
    }

    /** 保存配置 */
    @PostMapping
    @SaCheckPermission(value = {"ROOT", "CONFIG"}, mode = SaMode.OR)
    public ResponseEntity<?> save(@RequestBody SysConfig config) {
        sysConfigService.save(config);
        // 若保存的是 AI 配置，立即重建 AI 客户端
        if (config.getConfigKey() != null && config.getConfigKey().startsWith("ai.")) {
            aiModelClient.rebuildClient();
            embeddingClient.rebuildClient();
        }
        return ApiResponses.ok(config);
    }

    /** 删除配置 */
    @DeleteMapping("/{id}")
    @SaCheckPermission(value = {"ROOT", "CONFIG"}, mode = SaMode.OR)
    public ResponseEntity<?> delete(@PathVariable Long id) {
        sysConfigService.delete(id);
        return ApiResponses.ok(null);
    }

    /** 手动清除配置缓存 */
    @PostMapping("/evict-cache")
    @SaCheckPermission(value = {"ROOT", "CONFIG"}, mode = SaMode.OR)
    public ResponseEntity<?> evictCache() {
        sysConfigService.evictCache();
        aiModelClient.rebuildClient();
        embeddingClient.rebuildClient();
        return ApiResponses.ok(Map.of("message", "缓存已清除"));
    }

    /** AI 配置状态（是否已配置 apiKey）—— 无需 ROOT 权限，所有登录用户可查 */
    @GetMapping("/ai/status")
    public ResponseEntity<?> aiStatus() {
        return ApiResponses.ok(Map.of("configured", sysConfigService.isAiConfigured()));
    }
}
