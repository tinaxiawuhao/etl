package com.nxin.framework.message.listener;

import com.alibaba.fastjson.JSONObject;
import com.nxin.framework.entity.auth.User;
import com.nxin.framework.entity.kettle.ShellPublish;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.message.TaskExecutionEvent;
import com.nxin.framework.service.auth.UserService;
import com.nxin.framework.service.kettle.ShellPublishService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
public class TopicTaskExecutedListener {

    @Autowired
    private SimpMessagingTemplate simpMessagingTemplate;
    @Autowired
    private ShellPublishService shellPublishService;
    @Autowired
    private UserService userService;
    @Autowired
    private SimpUserRegistry simpUserRegistry;

    @Transactional
    public void onSuccess(TaskExecutionEvent event) {
        Long shellPublishId = event.getShellPublishId();
        Map<String, Object> headers = new HashMap<>();
        headers.put("type", "task_completed");
        ShellPublish shellPublish = shellPublishService.one(shellPublishId);
        JSONObject jsonObject = jsonObject(event);
        jsonObject.put("projectId", shellPublish.getProjectId());
        jsonObject.put("status", TaskExecutionEvent.STATUS_SUCCESS);
        sendToProjectMembers(shellPublish, jsonObject, headers);
    }

    @Transactional
    public void onFailure(TaskExecutionEvent event) {
        Long shellPublishId = event.getShellPublishId();
        Map<String, Object> headers = new HashMap<>();
        headers.put("type", "task_failure");
        ShellPublish shellPublish = shellPublishService.one(shellPublishId);
        JSONObject jsonObject = jsonObject(event);
        jsonObject.put("projectId", shellPublish.getProjectId());
        jsonObject.put("status", TaskExecutionEvent.STATUS_FAILED);
        sendToProjectMembers(shellPublish, jsonObject, headers);
    }

    private JSONObject jsonObject(TaskExecutionEvent event) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("etlRunId", event.getEtlRunId());
        jsonObject.put("name", event.getName());
        jsonObject.put("shellPublishId", event.getShellPublishId());
        jsonObject.put("shellId", event.getShellId());
        jsonObject.put("logChannelId", event.getLogChannelId());
        jsonObject.put("instanceId", event.getInstanceId());
        jsonObject.put("message", event.getMessage());
        return jsonObject;
    }

    private void sendToProjectMembers(ShellPublish shellPublish, JSONObject jsonObject, Map<String, Object> headers) {
        List<User> members = userService.findProjectMembersWithoutLoginContext(shellPublish.getProjectId());
        Set<String> onlineUsers = simpUserRegistry.getUsers().stream()
                .map(user -> user.getName())
                .collect(Collectors.toSet());
        log.info(
                "Task push resolving recipients, shellPublishId={}, projectId={}, memberEmails={}, onlineUsers={}",
                shellPublish.getId(),
                shellPublish.getProjectId(),
                members.stream().filter(member -> member != null).map(User::getEmail).collect(Collectors.toList()),
                onlineUsers
        );
        for (User member : members) {
            if (member == null || !StringUtils.hasText(member.getEmail())) {
                continue;
            }
            if (isOnline(member.getEmail())) {
                log.info("Task push send to online project member, shellPublishId={}, email={}", shellPublish.getId(), member.getEmail());
                simpMessagingTemplate.convertAndSendToUser(member.getEmail(), Constant.WEB_SOCKET_DESTINATION_MESSAGE, jsonObject, headers);
            } else {
                log.info("Task push skip offline project member, shellPublishId={}, email={}", shellPublish.getId(), member.getEmail());
            }
        }
    }

    private boolean isOnline(String email) {
        return StringUtils.hasText(email) && simpUserRegistry.getUser(email) != null;
    }
}
