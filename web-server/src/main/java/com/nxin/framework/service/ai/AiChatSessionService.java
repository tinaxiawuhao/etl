package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.ai.AiChatMessage;
import com.nxin.framework.entity.ai.AiChatSession;
import com.nxin.framework.entity.auth.User;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.ai.AiChatMessageMapper;
import com.nxin.framework.mapper.ai.AiChatSessionMapper;
import com.nxin.framework.security.permission.PermissionService;
import com.nxin.framework.security.permission.ResourcePrivilege;
import com.nxin.framework.service.kettle.ShellService;
import com.nxin.framework.vo.ai.AiChatVos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class AiChatSessionService {
    @Autowired
    private AiChatSessionMapper sessionMapper;
    @Autowired
    private AiChatMessageMapper messageMapper;
    @Autowired
    private PermissionService permissionService;
    @Autowired
    private ShellService shellService;

    @Transactional
    public AiChatVos.Session getOrCreate(Long shellId) {
        User user = permissionService.currentUser();
        Shell shell = requireReadableShell(shellId);
        AiChatSession existing = findOwned(user.getId(), shellId, "shell", "");
        if (existing != null) {
            refreshSnapshot(existing, shell);
            sessionMapper.updateById(existing);
            return toSessionVo(existing);
        }

        AiChatSession created = buildSession(user, shell, "shell", "", null, null);
        try {
            sessionMapper.insert(created);
            return toSessionVo(created);
        } catch (DuplicateKeyException duplicate) {
            AiChatSession concurrent = findOwned(user.getId(), shellId, "shell", "");
            if (concurrent == null) {
                throw duplicate;
            }
            return toSessionVo(concurrent);
        }
    }

    @Transactional
    public AiChatVos.Session getOrCreateNode(Long shellId,
                                             String componentKey,
                                             String componentType,
                                             String componentName) {
        if (componentKey == null || componentKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "组件标识不能为空");
        }
        User user = permissionService.currentUser();
        Shell shell = requireReadableShell(shellId);
        String normalizedKey = componentKey.trim();
        AiChatSession existing = findOwned(user.getId(), shellId, "node", normalizedKey);
        if (existing != null) {
            refreshSnapshot(existing, shell);
            existing.setComponentType(componentType);
            existing.setComponentName(componentName);
            sessionMapper.updateById(existing);
            return toSessionVo(existing);
        }

        AiChatSession created = buildSession(user, shell, "node", normalizedKey, componentType, componentName);
        try {
            sessionMapper.insert(created);
            return toSessionVo(created);
        } catch (DuplicateKeyException duplicate) {
            AiChatSession concurrent = findOwned(user.getId(), shellId, "node", normalizedKey);
            if (concurrent == null) {
                throw duplicate;
            }
            return toSessionVo(concurrent);
        }
    }

    @Transactional
    public List<AiChatVos.Message> currentMessages(Long sessionId) {
        AiChatSession session = requireOwnedSession(sessionId);
        messageMapper.interruptRoundStreaming(session.getId(), session.getCurrentRound());
        return messageMapper.selectList(new LambdaQueryWrapper<AiChatMessage>()
                        .eq(AiChatMessage::getSessionId, session.getId())
                        .eq(AiChatMessage::getRoundNo, session.getCurrentRound())
                        .orderByAsc(AiChatMessage::getId))
                .stream()
                .map(this::toMessageVo)
                .toList();
    }

    @Transactional
    public AiChatVos.Session clear(Long sessionId) {
        AiChatSession session = requireOwnedSession(sessionId);
        session.setCurrentRound(session.getCurrentRound() + 1);
        session.setLastActiveTime(LocalDateTime.now());
        sessionMapper.updateById(session);
        return toSessionVo(session);
    }

    public List<AiChatVos.History> history() {
        User user = permissionService.currentUser();
        List<AiChatVos.History> history = sessionMapper.selectHistory(user.getId());
        for (AiChatVos.History item : history) {
            if (!"available".equals(item.getAccessStatus())) {
                continue;
            }
            boolean readable;
            try {
                readable = permissionService.hasPermission(
                        String.valueOf(item.getProjectId()),
                        Constant.RESOURCE_CATEGORY_PROJECT,
                        Constant.RESOURCE_LEVEL_BUSINESS,
                        ResourcePrivilege.READ
                );
            } catch (RuntimeException missingResource) {
                readable = false;
            }
            if (!readable) {
                item.setAccessStatus("no_permission");
            }
        }
        return history;
    }

    @Transactional
    public void interrupt(Long sessionId, AiChatDtos.Interrupt request) {
        AiChatSession session = requireOwnedSession(sessionId);
        messageMapper.interruptStreaming(
                session.getId(),
                request.getRequestId(),
                request.getPartialContent()
        );
        session.setLastActiveTime(LocalDateTime.now());
        sessionMapper.updateById(session);
    }

    @Transactional
    public void markApplied(Long sessionId, Long messageId) {
        AiChatSession session = requireOwnedSession(sessionId);
        int updated = messageMapper.markApplied(session.getId(), messageId);
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "消息不可应用或已处理");
        }
        session.setLastActiveTime(LocalDateTime.now());
        sessionMapper.updateById(session);
    }

    public AiChatSession requireOwnedSession(Long sessionId) {
        User user = permissionService.currentUser();
        AiChatSession session = sessionMapper.selectOne(
                new LambdaQueryWrapper<AiChatSession>()
                        .eq(AiChatSession::getId, sessionId)
                        .eq(AiChatSession::getUserId, user.getId())
        );
        if (session == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "AI 会话不存在");
        }
        requireReadableShell(session.getShellId());
        return session;
    }

    public AiChatSession requireOwnedNodeSession(Long sessionId) {
        AiChatSession session = requireOwnedSession(sessionId);
        if (!"node".equals(session.getConversationScope())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "组件级 AI 推荐必须使用节点级会话");
        }
        return session;
    }

    private AiChatMessage insertMessage(AiChatSession session,
                                        String requestId,
                                        String role,
                                        String content,
                                        String commandType,
                                        String commandPayload,
                                        String status) {
        AiChatMessage message = new AiChatMessage();
        message.setSessionId(session.getId());
        message.setRoundNo(session.getCurrentRound());
        message.setRequestId(requestId);
        message.setRole(role);
        message.setContent(content);
        message.setCommandType(commandType);
        message.setCommandPayload(commandPayload);
        message.setStatus(status);
        message.setCreateTime(LocalDateTime.now());
        message.setVersion(1);
        messageMapper.insert(message);
        return message;
    }

    private Shell requireReadableShell(Long shellId) {
        Shell shell = shellService.activeById(shellId);
        if (shell == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "脚本不存在");
        }
        permissionService.checkPermission(
                shell.getProjectId().toString(),
                Constant.RESOURCE_CATEGORY_PROJECT,
                Constant.RESOURCE_LEVEL_BUSINESS,
                ResourcePrivilege.READ
        );
        return shell;
    }

    private AiChatSession findOwned(Long userId, Long shellId, String conversationScope, String componentKey) {
        return sessionMapper.selectOne(new LambdaQueryWrapper<AiChatSession>()
                .eq(AiChatSession::getUserId, userId)
                .eq(AiChatSession::getShellId, shellId)
                .eq(AiChatSession::getConversationScope, conversationScope)
                .eq(AiChatSession::getComponentKey, componentKey == null ? "" : componentKey));
    }

    private AiChatSession buildSession(User user,
                                       Shell shell,
                                       String conversationScope,
                                       String componentKey,
                                       String componentType,
                                       String componentName) {
        AiChatSession created = new AiChatSession();
        created.setUserId(user.getId());
        created.setShellId(shell.getId());
        created.setProjectId(shell.getProjectId());
        created.setShellCategory(toAiCategory(shell.getCategory()));
        created.setConversationScope(conversationScope);
        created.setComponentKey(componentKey == null ? "" : componentKey);
        created.setComponentType(componentType);
        created.setComponentName(componentName);
        created.setTitle(shell.getName());
        created.setCurrentRound(1);
        created.setStatus("active");
        created.setLastActiveTime(LocalDateTime.now());
        created.setVersion(1);
        return created;
    }

    private void refreshSnapshot(AiChatSession session, Shell shell) {
        session.setProjectId(shell.getProjectId());
        session.setShellCategory(toAiCategory(shell.getCategory()));
        session.setTitle(shell.getName());
        session.setStatus("active");
        session.setLastActiveTime(LocalDateTime.now());
    }

    private String toAiCategory(String category) {
        return Objects.equals(Constant.JOB, category) ? "job" : "transform";
    }

    private AiChatVos.Session toSessionVo(AiChatSession source) {
        AiChatVos.Session target = new AiChatVos.Session();
        target.setId(source.getId());
        target.setShellId(source.getShellId());
        target.setProjectId(source.getProjectId());
        target.setShellCategory(source.getShellCategory());
        target.setConversationScope(source.getConversationScope());
        target.setComponentKey(source.getComponentKey());
        target.setComponentType(source.getComponentType());
        target.setComponentName(source.getComponentName());
        target.setTitle(source.getTitle());
        target.setCurrentRound(source.getCurrentRound());
        target.setOrchestrationStage(source.getOrchestrationStage());
        target.setOrchestrationContext(source.getOrchestrationContext());
        target.setLastActiveTime(source.getLastActiveTime());
        return target;
    }

    private AiChatVos.Message toMessageVo(AiChatMessage source) {
        AiChatVos.Message target = new AiChatVos.Message();
        target.setId(source.getId());
        target.setSessionId(source.getSessionId());
        target.setRoundNo(source.getRoundNo());
        target.setRequestId(source.getRequestId());
        target.setRole(source.getRole());
        target.setContent(source.getContent());
        target.setExtractedXml(source.getExtractedXml());
        target.setCommandType(source.getCommandType());
        target.setCommandPayload(source.getCommandPayload());
        target.setStatus(source.getStatus());
        target.setErrorMessage(source.getErrorMessage());
        target.setCreateTime(source.getCreateTime());
        target.setModifyTime(source.getModifyTime());
        return target;
    }
}
