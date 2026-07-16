package com.nxin.framework.controller.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nxin.framework.entity.ai.AiPromptTemplate;
import com.nxin.framework.mapper.ai.AiPromptTemplateMapper;
import com.nxin.framework.service.ai.PromptTemplateService;
import com.nxin.framework.util.ApiResponses;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * AI 提示词模板管理接口
 */
@RestController
@RequestMapping
@SaCheckPermission(value = {"ROOT", "PROMPT_TEMPLATE"}, mode = SaMode.OR)
public class AiPromptTemplateController {

    @Autowired
    private AiPromptTemplateMapper templateMapper;

    @Autowired
    private PromptTemplateService promptTemplateService;

    /** 查询所有模板（按 sort_order 排序） */
    @GetMapping("/ai/prompt-templates")
    public ResponseEntity<?> list() {
        List<AiPromptTemplate> templates = templateMapper.selectList(
                new LambdaQueryWrapper<AiPromptTemplate>()
                        .orderByAsc(AiPromptTemplate::getSortOrder)
                        .orderByDesc(AiPromptTemplate::getVersion)
        );
        return ApiResponses.ok(templates);
    }

    /** 保存模板（有 id 更新，无 id 新增） */
    @PostMapping("/ai/prompt-templates")
    public ResponseEntity<?> save(@RequestBody AiPromptTemplate template) {
        if (template.getId() != null) {
            // 更新
            templateMapper.updateById(template);
        } else {
            // 新增：自动计算 version
            Integer maxVersion = getMaxVersion(template.getCode());
            template.setVersion(maxVersion + 1);
            if (template.getStatus() == null) {
                template.setStatus("1");
            }
            templateMapper.insert(template);
        }
        promptTemplateService.evictCache();
        return ApiResponses.ok(template);
    }

    /** 删除模板 */
    @DeleteMapping("/ai/prompt-templates/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        templateMapper.deleteById(id);
        promptTemplateService.evictCache();
        return ApiResponses.ok(null);
    }

    /** 激活指定版本（同 code 其他版本置为 status=0） */
    @PostMapping("/ai/prompt-templates/{id}/activate")
    public ResponseEntity<?> activate(@PathVariable Long id) {
        AiPromptTemplate target = templateMapper.selectById(id);
        if (target == null) {
            return ApiResponses.notFound(0, "模板不存在");
        }
        // 同 code 全部置为历史
        templateMapper.update(null,
                new LambdaUpdateWrapper<AiPromptTemplate>()
                        .eq(AiPromptTemplate::getCode, target.getCode())
                        .set(AiPromptTemplate::getStatus, "0")
        );
        // 激活目标版本
        target.setStatus("1");
        templateMapper.updateById(target);
        promptTemplateService.evictCache();
        return ApiResponses.ok(target);
    }

    /** 手动清除提示词缓存 */
    @PostMapping("/ai/prompt-templates/evict-cache")
    public ResponseEntity<?> evictCache() {
        promptTemplateService.evictCache();
        return ApiResponses.ok(Map.of("message", "缓存已清除"));
    }

    // ─── 内部方法 ─────────────────────────────────────────────────────

    private Integer getMaxVersion(String code) {
        if (code == null || code.isEmpty()) {
            return 0;
        }
        List<AiPromptTemplate> existing = templateMapper.selectList(
                new LambdaQueryWrapper<AiPromptTemplate>()
                        .eq(AiPromptTemplate::getCode, code)
                        .orderByDesc(AiPromptTemplate::getVersion)
                        .last("LIMIT 1")
        );
        return existing.isEmpty() ? 0 : existing.get(0).getVersion();
    }
}
