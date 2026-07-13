package com.nxin.framework.controller.ai;

import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.service.ai.AiChatSessionService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ai/sessions")
public class AiChatSessionController {
    @Autowired
    private AiChatSessionService service;

    @GetMapping("/shell/{shellId}")
    public ResponseEntity<?> getOrCreate(@PathVariable Long shellId) {
        return ResponseEntity.ok(service.getOrCreate(shellId));
    }

    @GetMapping("/shell/{shellId}/node")
    public ResponseEntity<?> getOrCreateNode(@PathVariable Long shellId,
                                             @RequestParam String componentKey,
                                             @RequestParam(required = false) String componentType,
                                             @RequestParam(required = false) String componentName) {
        return ResponseEntity.ok(service.getOrCreateNode(shellId, componentKey, componentType, componentName));
    }

    @GetMapping("/{sessionId}/messages")
    public ResponseEntity<?> messages(@PathVariable Long sessionId) {
        return ResponseEntity.ok(service.currentMessages(sessionId));
    }

    @PostMapping("/{sessionId}/clear")
    public ResponseEntity<?> clear(@PathVariable Long sessionId) {
        return ResponseEntity.ok(service.clear(sessionId));
    }

    @PostMapping("/{sessionId}/interrupt")
    public ResponseEntity<?> interrupt(@PathVariable Long sessionId,
                                       @Valid @RequestBody AiChatDtos.Interrupt request) {
        service.interrupt(sessionId, request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{sessionId}/messages/{messageId}/applied")
    public ResponseEntity<?> markApplied(@PathVariable Long sessionId,
                                         @PathVariable Long messageId) {
        service.markApplied(sessionId, messageId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/history")
    public ResponseEntity<?> history() {
        return ResponseEntity.ok(service.history());
    }
}
