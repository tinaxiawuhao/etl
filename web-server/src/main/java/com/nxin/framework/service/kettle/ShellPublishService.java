package com.nxin.framework.service.kettle;

import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nxin.framework.entity.kettle.AttachmentStorage;
import com.nxin.framework.entity.kettle.RunningProcess;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.entity.kettle.ShellPublish;
import com.nxin.framework.entity.task.EtlRun;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.exception.*;
import com.nxin.framework.mapper.kettle.ShellPublishMapper;
import com.nxin.framework.message.EtlRunDispatchMessage;
import com.nxin.framework.message.EtlRunDispatchQueue;
import com.nxin.framework.message.WorkerControlMessage;
import com.nxin.framework.message.WorkerControlQueue;
import com.nxin.framework.request.TaskReq;
import com.nxin.framework.security.auth.LoginContext;
import com.nxin.framework.service.task.EtlRunService;
import com.nxin.framework.service.task.ScheduleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.quartz.SchedulerException;

import java.io.File;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ShellPublishService extends ServiceImpl<ShellPublishMapper, ShellPublish> {
    @Autowired
    private RunningProcessService runningProcessService;
    @Autowired
    private ShellService shellService;
    @Autowired
    private AttachmentStorageService attachmentStorageService;
    @Autowired
    private LoginContext loginContext;
    @Autowired
    private ScheduleService scheduleService;
    @Autowired
    private EtlRunService etlRunService;
    @Autowired
    private EtlRunDispatchQueue dispatchQueue;
    @Autowired
    private WorkerControlQueue workerControlQueue;
    @Autowired
    private com.nxin.framework.mapper.kettle.ShellMapper shellMapper;
    @Autowired
    private ShellStepFieldMetadataService shellStepFieldMetadataService;

    public ShellPublish one(Long id) {
        return getBaseMapper().selectById(id);
    }

    public ShellPublish activeById(Long id) {
        LambdaQueryWrapper<ShellPublish> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ShellPublish::getId, id);
        queryWrapper.eq(ShellPublish::getStatus, Constant.ACTIVE);
        return getBaseMapper().selectOne(queryWrapper);
    }

    public ShellPublish latestDeployedByShellId(Long shellId) {
        if (shellId == null) {
            return null;
        }
        return getBaseMapper().selectLatestByProdAndShellId(shellId);
    }

    public ShellPublish requireLatestDeployedByShellId(Long shellId) {
        ShellPublish shellPublish = latestDeployedByShellId(shellId);
        if (shellPublish == null) {
            throw new IllegalStateException("No deployed publish found for shell " + shellId);
        }
        return shellPublish;
    }

    public List<Map<String, String>> runtimeScriptXmlList(Long shellPublishId) {
        ShellPublish shellPublish = getBaseMapper().selectById(shellPublishId);
        if (shellPublish == null) {
            throw new IllegalStateException("Shell publish not found: " + shellPublishId);
        }
        return runtimeScriptXmlList(shellPublish);
    }

    public List<Map<String, String>> latestDeployedScriptXmlList(Long shellId) {
        return runtimeScriptXmlList(requireLatestDeployedByShellId(shellId));
    }

    public List<String> runtimeAttachmentOrDownloadDirList(Long shellPublishId) {
        ShellPublish shellPublish = getBaseMapper().selectById(shellPublishId);
        if (shellPublish == null) {
            return Collections.emptyList();
        }
        List<ShellPublish> publishes = new ArrayList<>();
        publishes.add(shellPublish);
        Set<Long> referenceIds = referenceIdSet(shellPublish.getReference());
        if (!referenceIds.isEmpty()) {
            publishes.addAll(this.listByIds(referenceIds));
        }
        List<Long> shellIdList = publishes.stream()
                .map(ShellPublish::getShellId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        return latestAttachmentDirs(attachmentStorageList(shellIdList));
    }

    private List<Map<String, String>> runtimeScriptXmlList(ShellPublish shellPublish) {
        List<ShellPublish> publishes = new ArrayList<>();
        publishes.add(shellPublish);
        Set<Long> referenceIds = referenceIdSet(shellPublish.getReference());
        if (!referenceIds.isEmpty()) {
            publishes.addAll(this.listByIds(referenceIds));
        }
        List<Long> shellIds = publishes.stream()
                .map(ShellPublish::getShellId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        List<Shell> shells = shellIds.isEmpty() ? Collections.emptyList() : shellMapper.selectBatchIds(shellIds);
        List<Map<String, String>> payloads = scriptXmlPayloads(publishes, shells);
        if (payloads.isEmpty()) {
            throw new IllegalStateException("No executable XML found for publish " + shellPublish.getId());
        }
        return payloads;
    }

    public IPage<ShellPublish> online(String name, String streaming, Set<Long> ids, int pageNo, int pageSize) {
        Page<ShellPublish> page = new Page<>(pageNo, pageSize);
        QueryWrapper<ShellPublish> queryWrapper = new QueryWrapper<>();
        queryWrapper.in(ShellPublish.ID_COLUMN, ids);
        if (StringUtils.hasLength(name)) {
            queryWrapper.likeRight(ShellPublish.NAME_COLUMN, name);
        }
        queryWrapper.eq(ShellPublish.STREAMING_COLUMN, streaming);
        return getBaseMapper().selectPage(page, queryWrapper);
    }

    public IPage<ShellPublish> findHistories(Long shellId, int pageNo, int pageSize) {
        Page<ShellPublish> page = new Page<>(pageNo, pageSize);
        QueryWrapper<ShellPublish> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(ShellPublish.STATUS_COLUMN, Constant.ACTIVE);
        queryWrapper.eq(ShellPublish.SHELL_ID_COLUMN, shellId);
        queryWrapper.orderByDesc(ShellPublish.CREATE_TIME_COLUMN);
        return getBaseMapper().selectPage(page, queryWrapper);
    }

//    public List<ShellPublish> references(ShellPublish shellPublish, Long tenantId) {
//        if (StringUtils.hasLength(shellPublish.getReference())) {
//            long[] ids = Arrays.asList(shellPublish.getReference().split(",")).stream().mapToLong(Long::parseLong).toArray();
//            return getBaseMapper().findAllByIdInAndTenantId(ids, tenantId);
//        }
//        return Collections.EMPTY_LIST;
//    }

    /**
     * 创建历史版本
     *
     * @param shell
     */
    @Transactional
    public void save(Shell shell, String description) throws RecordsNotMatchException {
        if (shell.getExecutable()) {
            if (!StringUtils.hasLength(shell.getGraphXml()) || !StringUtils.hasLength(shell.getKettleXml())) {
                throw new UnExecutableException();
            }
            ShellPublish shellPublish = new ShellPublish();
            shellPublish.setName(shell.getName());
            shellPublish.setProjectId(shell.getProjectId());
            shellPublish.setShellId(shell.getId());
            shellPublish.setDescription(description);
            shellPublish.setStreaming(shell.getStreaming());
            shellPublish.setStatus(Constant.ACTIVE);
            shellPublish.setVersion(1);
            shellPublish.setCreator(loginContext.currentUsername());
            String reference = shell.getReference();
            List<ShellPublish> referencedList = new ArrayList<>(0);
            if (StringUtils.hasLength(reference)) {
                String[] references = reference.split(",");
                List<String> unpublishedNames = new ArrayList<>();
                for (String referenceId : references) {
                    ShellPublish latestReferenceShellPublish = getBaseMapper().selectLatestByShellId(Long.parseLong(referenceId));
                    if (latestReferenceShellPublish != null) {
                        referencedList.add(latestReferenceShellPublish);
                    } else {
                        Shell refShell = shellMapper.selectById(Long.parseLong(referenceId));
                        unpublishedNames.add(refShell != null ? refShell.getName() : referenceId);
                    }
                }
                // 如果关联脚本有未发布的，将抛出异常
                if (referencedList.size() != references.length) {
                    throw new RecordsNotMatchException(
                            "关联脚本 [" + String.join(", ", unpublishedNames) + "] 尚未发布，请先发布后再试");
                }
                shellPublish.setReference(referencedList.stream().map(item -> String.valueOf(item.getId())).collect(Collectors.joining(",")));
            }
            shellPublish.setGraphXml(shell.getGraphXml());
            shellPublish.setKettleXml(shell.getKettleXml());
            getBaseMapper().insert(shellPublish);
            shellStepFieldMetadataService.snapshotPublishMetadata(shellPublish);
        }
    }

    /**
     * 上线新版并下线旧版
     *
     * @param shellPublish
     */
    @Transactional
    public void deploySchedule(ShellPublish shellPublish, String cron, int misfire) {
        ShellPublish deployedShellPublish = getBaseMapper().selectLatestByProdAndShellId(shellPublish.getShellId()); // 获取目前正在运行的发布
        if (deployedShellPublish != null) {
            List<ShellPublish> deployedShellPublishes = new ArrayList<>(0);
            // 将关联脚本也一并下线
            String reference = deployedShellPublish.getReference();
            if (StringUtils.hasLength(reference)) {
                List<Long> referenceIds = Arrays.stream(reference.split(",")).map(Long::parseLong).collect(Collectors.toList());
                deployedShellPublishes.addAll(this.listByIds(referenceIds));
            }
            if (StringUtils.hasLength(deployedShellPublish.getTaskId())) {
                scheduleService.stop(taskReq(deployedShellPublish, deployedShellPublish.getTaskId(), null, null));
            }
            deployedShellPublishes.add(deployedShellPublish);
            deployedShellPublishes.forEach(deployed -> deployed.setProd(Constant.INACTIVE));
            this.updateBatchById(deployedShellPublishes); // 将正在执行的脚本更新为下线状态
        }
        Set<Long> idList = new HashSet<>();
        idList.add(shellPublish.getId());
        String taskId = UUID.randomUUID().toString();
        String reference = shellPublish.getReference();
        idList.addAll(referenceIdSet(reference));
        List<ShellPublish> updateShellPublishes = this.listByIds(idList);
        LocalDateTime deployTime = LocalDateTime.now();
        updateShellPublishes.forEach(item -> {
            item.setProd(Constant.ACTIVE);
            item.setTaskId(taskId);
            item.setDeployTime(deployTime);
        });
        this.updateBatchById(updateShellPublishes);
        List<Long> shellIdList = updateShellPublishes.stream().map(ShellPublish::getShellId).collect(Collectors.toList());
        List<AttachmentStorage> attachmentStorageList = attachmentStorageList(shellIdList);
        List<String> attachmentOrDownloadDirList = latestAttachmentDirs(attachmentStorageList);
        Map<String, Object> payload = workerRuntimePayload(shellPublish, attachmentOrDownloadDirList, UUID.randomUUID() + File.separator);
        TaskReq taskReq = new TaskReq();
        taskReq.setCron(cron);
        taskReq.setDescription(shellPublish.getName());
        taskReq.setId(taskId);
        taskReq.setGroup(shellPublish.getProjectId().toString());
        taskReq.setMisfire(misfire);
        taskReq.setData(jsonString(payload));
        try {
            scheduleService.createJob(taskReq);
        } catch (SchedulerException e) {
            throw new CreateJobException(e);
        }
    }

    /**
     * 发布cdc任务
     *
     * @param shellPublish
     */
    @Transactional
    public void deployStreaming(ShellPublish shellPublish) {
        ShellPublish deployedShellPublish = getBaseMapper().selectLatestByProdAndShellId(shellPublish.getShellId()); // 获取目前正在运行的发布
        if (deployedShellPublish != null) {
            RunningProcess runningProcess = runningProcessService.shellPublishId(deployedShellPublish.getId());
            shutdownRunningProcess(runningProcess);
            // 将关联脚本也一并下线
            List<ShellPublish> deployedShellPublishes = new ArrayList<>(0);
            String reference = deployedShellPublish.getReference();
            if (StringUtils.hasLength(reference)) {
                List<Long> referenceIds = Arrays.stream(reference.split(",")).map(Long::parseLong).collect(Collectors.toList());
                deployedShellPublishes.addAll(this.listByIds(referenceIds));
            }
            deployedShellPublishes.add(deployedShellPublish);
            deployedShellPublishes.forEach(deployed -> deployed.setProd(Constant.INACTIVE));
            this.updateBatchById(deployedShellPublishes); // 将正在执行的脚本更新为下线状态
        }
        Set<Long> idList = new HashSet<>();
        idList.add(shellPublish.getId());
        String taskId = UUID.randomUUID().toString();
        String reference = shellPublish.getReference();
        idList.addAll(referenceIdSet(reference));
        List<ShellPublish> updateShellPublishes = this.listByIds(idList);
        LocalDateTime deployTime = LocalDateTime.now();
        updateShellPublishes.forEach(item -> {
            item.setProd(Constant.ACTIVE);
            item.setTaskId(taskId);
            item.setDeployTime(deployTime);
        });
        this.updateBatchById(updateShellPublishes);
        List<Long> shellIdList = updateShellPublishes.stream().map(ShellPublish::getShellId).collect(Collectors.toList());
        List<String> attachmentOrDownloadDirList = latestAttachmentDirs(attachmentStorageList(shellIdList));
        Long etlRunId = etlRunService.createPending(
                shellPublish.getProjectId(),
                shellPublish.getShellId(),
                shellPublish.getId(),
                taskId,
                LocalDateTime.now(),
                EtlRun.RUN_TYPE_STREAMING).getId();
        try {
            EtlRunDispatchMessage message = new EtlRunDispatchMessage();
            message.setEtlRunId(etlRunId);
            message.setRunType(EtlRun.RUN_TYPE_STREAMING);
            message.setRetryCount(0);
            message.setAttachmentOrDownloadDirList(attachmentOrDownloadDirList);
            dispatchQueue.publish(message);
        } catch (Throwable e) {
            etlRunService.markFailed(etlRunId, null, e.getMessage());
            throw new CreateJobException(e);
        }
    }

    @Transactional
    public void stop(ShellPublish shellPublish) {
        if (Constant.BATCH.equals(shellPublish.getStreaming())) {
            scheduleService.stop(taskReq(shellPublish, shellPublish.getTaskId(), null, null));
            shutdownRunningProcess(runningProcessService.shellPublishId(shellPublish.getId()));
        } else {
            shutdownRunningProcess(runningProcessService.shellPublishId(shellPublish.getId()));
        }
        List<Long> ids = new ArrayList<>(referenceIdSet(shellPublish.getReference()));
        List<ShellPublish> shellPublishes = ids.isEmpty() ? new ArrayList<>() : this.listByIds(ids);
        shellPublishes.add(shellPublish);
        shellPublishes.forEach(item -> item.setProd(Constant.INACTIVE));
        this.updateBatchById(shellPublishes);
    }

    private TaskReq taskReq(ShellPublish shellPublish, String taskId, String cron, Integer misfire) {
        TaskReq taskReq = new TaskReq();
        taskReq.setGroup(shellPublish.getProjectId().toString());
        taskReq.setId(taskId);
        taskReq.setCron(cron);
        taskReq.setMisfire(misfire);
        return taskReq;
    }

    private void shutdownRunningProcess(RunningProcess runningProcess) {
        if (runningProcess == null) {
            return;
        }
        EtlRun etlRun = etlRunService.runningByProcessId(runningProcess.getId());
        WorkerControlMessage stopCommand = stopCommand(runningProcess, etlRun);
        if (stopCommand != null) {
            workerControlQueue.publish(stopCommand);
        }
    }

    private WorkerControlMessage stopCommand(RunningProcess runningProcess, EtlRun etlRun) {
        if (runningProcess == null || etlRun == null || !StringUtils.hasLength(etlRun.getWorkerId())) {
            return null;
        }
        WorkerControlMessage message = new WorkerControlMessage();
        message.setCommand(WorkerControlMessage.COMMAND_STOP);
        message.setWorkerId(etlRun.getWorkerId());
        message.setEtlRunId(etlRun.getId());
        message.setRunningProcessId(runningProcess.getId());
        message.setProjectId(runningProcess.getProjectId());
        message.setShellId(runningProcess.getShellId());
        message.setShellPublishId(runningProcess.getShellPublishId());
        message.setInstanceId(runningProcess.getInstanceId());
        message.setInstanceName(runningProcess.getInstanceName());
        message.setCategory(runningProcess.getCategory());
        message.setPublishTime(LocalDateTime.now());
        return message;
    }

    public static List<Map<String, String>> scriptXmlPayloads(List<ShellPublish> publishes, List<Shell> shells) {
        Map<Long, ShellPublish> publishByShellId = publishes.stream()
                .collect(Collectors.toMap(ShellPublish::getShellId, Function.identity()));
        List<Map<String, String>> scriptXmlList = new ArrayList<>();
        for (Shell shell : shells) {
            ShellPublish publish = publishByShellId.get(shell.getId());
            if (publish == null || !StringUtils.hasLength(publish.getKettleXml())) {
                continue;
            }
            String suffix = Constant.JOB.equals(shell.getCategory()) ? Constant.JOB_SUFFIX : Constant.TRANS_SUFFIX;
            Map<String, String> scriptXml = new HashMap<>();
            scriptXml.put("name", shell.getId() + Constant.DOT + suffix);
            scriptXml.put("nativePath", shell.getProjectId() + File.separator + shell.getParentId() + File.separator);
            scriptXml.put("kettleXml", publish.getKettleXml());
            scriptXmlList.add(scriptXml);
        }
        return scriptXmlList;
    }

    public static List<String> latestAttachmentDirs(List<AttachmentStorage> attachmentStorageList) {
        if (attachmentStorageList == null || attachmentStorageList.isEmpty()) {
            return Collections.emptyList();
        }
        return attachmentStorageList.stream()
                .collect(Collectors.groupingBy(AttachmentStorage::getShellId))
                .values()
                .stream()
                .map(value -> value.stream().max(Comparator.comparing(AttachmentStorage::getModifyTime)).orElse(null))
                .filter(Objects::nonNull)
                .map(AttachmentStorage::getStorageDir)
                .filter(StringUtils::hasLength)
                .collect(Collectors.toList());
    }

    public static Map<String, Object> workerRuntimePayload(ShellPublish shellPublish, List<String> attachmentOrDownloadDirList, String rootPath) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("id", shellPublish.getId().toString());
        payload.put("shellPublishId", shellPublish.getId().toString());
        payload.put("attachmentOrDownloadDirList", attachmentOrDownloadDirList == null ? Collections.emptyList() : attachmentOrDownloadDirList);
        payload.put("rootPath", rootPath);
        payload.put("shellId", shellPublish.getShellId().toString());
        payload.put("projectId", shellPublish.getProjectId().toString());
        return payload;
    }

    private static String jsonString(Map<String, Object> payload) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.putAll(payload);
        return jsonObject.toString();
    }

    private List<AttachmentStorage> attachmentStorageList(List<Long> shellIdList) {
        if (shellIdList.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<AttachmentStorage> attachmentStorageLambdaQueryWrapper = new LambdaQueryWrapper<>();
        attachmentStorageLambdaQueryWrapper.in(AttachmentStorage::getShellId, shellIdList);
        return attachmentStorageService.list(attachmentStorageLambdaQueryWrapper);
    }

    private Set<Long> referenceIdSet(String reference) {
        if (!StringUtils.hasLength(reference)) {
            return Collections.emptySet();
        }
        return Arrays.stream(reference.split(",")).filter(StringUtils::hasLength).map(Long::parseLong).collect(Collectors.toSet());
    }

}
