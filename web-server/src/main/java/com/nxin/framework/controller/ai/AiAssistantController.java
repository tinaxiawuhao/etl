package com.nxin.framework.controller.ai;

import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.service.ai.AiAssistantService;
import com.nxin.framework.service.ai.AiChatSessionService;
import com.nxin.framework.service.ai.AiChatStreamService;
import com.nxin.framework.service.ai.ComponentFormSchemaAuditService;
import com.nxin.framework.service.ai.semantic.AiSemanticStateService;
import jakarta.validation.Valid;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/ai")
public class AiAssistantController {

    @Autowired
    private AiAssistantService aiAssistantService;
    @Autowired
    private AiChatStreamService aiChatStreamService;
    @Autowired
    private AiChatSessionService aiChatSessionService;
    @Autowired
    private ComponentFormSchemaAuditService componentFormSchemaAuditService;
    @Autowired(required = false)
    private AiSemanticStateService semanticStateService;

    /**
     * 获取所有组件元数据（供 AI 知识库 / 前端展示）
     */
    @GetMapping("/components/metadata")
    public ResponseEntity<?> listComponentMetadata() {
        List<Map<String, Object>> metadata = aiAssistantService.listAllComponentsWithProperties();
        return ResponseEntity.ok(metadata);
    }

    @GetMapping("/components/form-schema/validate")
    public ResponseEntity<?> validateComponentFormSchema() {
        return ResponseEntity.ok(componentFormSchemaAuditService.validateAll());
    }

    /**
     * 获取 AI 系统提示词（调试用）
     */
    @GetMapping("/system-prompt")
    public ResponseEntity<?> getSystemPrompt() {
        return ResponseEntity.ok(Map.of("systemPrompt", aiAssistantService.buildSystemPrompt(null)));
    }

    /**
     * AI 聊天接口（SSE 流式输出）
     */
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@Valid @RequestBody AiChatDtos.Chat request) {
        SseEmitter emitter = new SseEmitter(120_000L); // 2 分钟超时
        // SseEmitter 会缓存控制器返回前发送的事件。当前线程执行可确保
        // Sa-Token 登录上下文和权限校验完整可用。
        aiChatStreamService.chat(request, emitter);

        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> emitter.complete());

        return emitter;
    }

    @PostMapping("/node/{sessionId}/form-saved")
    public ResponseEntity<?> saveNodeFormContext(
            @PathVariable Long sessionId,
            @RequestBody NodeFormSavedRequest request) {
        if (semanticStateService == null) {
            return ResponseEntity.ok(Map.of("updated", false, "reason", "AiSemanticStateService not available"));
        }
        var session = aiChatSessionService.requireOwnedNodeSession(sessionId);
        AiChatDtos.Chat chat = new AiChatDtos.Chat();
        chat.setRequestId(request.getRequestId() == null || request.getRequestId().isBlank()
                ? java.util.UUID.randomUUID().toString()
                : request.getRequestId());
        chat.setMessage(request.getMessage() == null || request.getMessage().isBlank()
                ? "用户保存节点表单"
                : request.getMessage());
        Map<String, Object> updated = semanticStateService.publishNodeFormSaved(session, chat, request.getForm());
        return ResponseEntity.ok(Map.of("updated", !updated.isEmpty()));
    }

    @Data
    public static class NodeFormSavedRequest {
        private String requestId;
        private String message;
        private Map<String, Object> form;
    }
}
