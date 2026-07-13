package com.nxin.framework.service.task;

import com.nxin.framework.service.kettle.ShellPublishService;
import org.springframework.util.CollectionUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public class WorkerTaskPayload {

    private final Long shellPublishId;
    private final Long shellId;
    private final Long projectId;
    private final String rootPath;
    private final List<Map<String, String>> scriptXmlList;
    private final List<String> attachmentOrDownloadDirList;

    private WorkerTaskPayload(
            Long shellPublishId,
            Long shellId,
            Long projectId,
            String rootPath,
            List<Map<String, String>> scriptXmlList,
            List<String> attachmentOrDownloadDirList) {
        this.shellPublishId = shellPublishId;
        this.shellId = shellId;
        this.projectId = projectId;
        this.rootPath = rootPath;
        this.scriptXmlList = scriptXmlList == null ? Collections.emptyList() : scriptXmlList;
        this.attachmentOrDownloadDirList = attachmentOrDownloadDirList == null ? Collections.emptyList() : attachmentOrDownloadDirList;
    }

    public static WorkerTaskPayload from(Map<String, Object> data) {
        return new WorkerTaskPayload(
                numberValue(data.get("shellPublishId"), data.get("id")),
                numberValue(data.get("shellId")),
                numberValue(data.get("projectId")),
                (String) data.get("rootPath"),
                (List<Map<String, String>>) data.get("scriptXmlList"),
                (List<String>) data.get("attachmentOrDownloadDirList"));
    }

    public List<Map<String, String>> resolveScriptXmlList(ShellPublishService shellPublishService, boolean latestDeployed) {
        if (!CollectionUtils.isEmpty(scriptXmlList)) {
            return scriptXmlList;
        }
        if (latestDeployed && shellId != null) {
            return shellPublishService.latestDeployedScriptXmlList(shellId);
        }
        return shellPublishService.runtimeScriptXmlList(shellPublishId);
    }

    public Long currentShellPublishId(ShellPublishService shellPublishService) {
        if (shellId == null) {
            return shellPublishId;
        }
        return shellPublishService.requireLatestDeployedByShellId(shellId).getId();
    }

    public Long shellPublishId() {
        return shellPublishId;
    }

    public Long shellId() {
        return shellId;
    }

    public Long projectId() {
        return projectId;
    }

    public String rootPath() {
        return rootPath;
    }

    public List<String> attachmentOrDownloadDirList() {
        return attachmentOrDownloadDirList;
    }

    private static Long numberValue(Object value, Object fallback) {
        Long number = numberValue(value);
        return number == null ? numberValue(fallback) : number;
    }

    private static Long numberValue(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String string && !string.isBlank()) {
            return Long.parseLong(string);
        }
        return null;
    }
}
