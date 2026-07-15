package com.nxin.framework.controller.task;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nxin.framework.dto.CrudDto;
import com.nxin.framework.dto.kettle.ShellPublishDto;
import com.nxin.framework.dto.task.EtlRunHistoryDto;
import com.nxin.framework.entity.kettle.RunningProcess;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.entity.kettle.ShellPublish;
import com.nxin.framework.entity.task.EtlRun;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.log.TaskLogRecord;
import com.nxin.framework.log.TaskLogStorageService;
import com.nxin.framework.message.WorkerControlMessage;
import com.nxin.framework.message.WorkerControlQueue;
import com.nxin.framework.util.ApiResponses;
import com.nxin.framework.request.TaskReq;
import com.nxin.framework.response.CronTriggerRes;
import com.nxin.framework.security.permission.PermissionQueryService;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.security.permission.ResourcePrivilege;
import com.nxin.framework.security.permission.EtlRunProjectPermissionResolver;
import com.nxin.framework.security.permission.ShellPublishProjectPermissionResolver;
import com.nxin.framework.service.kettle.RunningProcessService;
import com.nxin.framework.service.kettle.ShellPublishService;
import com.nxin.framework.service.kettle.ShellService;
import com.nxin.framework.service.task.EtlRunService;
import com.nxin.framework.service.task.ScheduleService;
import com.nxin.framework.vo.PageVo;
import com.nxin.framework.vo.task.EtlRunHistoryVo;
import com.nxin.framework.vo.task.TaskDependencyShellVo;
import com.nxin.framework.vo.task.TaskVo;
import org.quartz.SchedulerException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@SaCheckPermission(value = {"ROOT", "BATCH", "STREAMING", "PROCESS", "LOG"}, mode = SaMode.OR)
@RestController
public class TaskController {
    @Autowired
    private ShellPublishService shellPublishService;
    @Autowired
    private ShellService shellService;
    @Autowired
    private EtlRunService etlRunService;
    @Autowired
    private ScheduleService scheduleService;
    @Autowired
    private RunningProcessService runningProcessService;
    @Autowired
    private TaskLogStorageService taskLogStorageService;
    @Autowired
    private PermissionQueryService permissionQueryService;
    @Autowired
    private WorkerControlQueue workerControlQueue;

    @PostMapping("/task/batches")
    public ResponseEntity<?> runningBatchTasks(@RequestBody CrudDto crudDto) {
        List<Long> projectIdList = permissionQueryService.readableProjectIds();
        if (!projectIdList.isEmpty()) {
            PageVo<TaskVo> taskVoPageVo;
            List<CronTriggerRes> cronTriggerResList = scheduleService.findAllCronTrigger(projectIdList.stream().map(String::valueOf).collect(Collectors.toList()));
                Map<Long, CronTriggerRes> shellMap = cronTriggerResList.stream()
                        .filter(item -> item.getShellPublishId() != null)
                        .collect(Collectors.toMap(CronTriggerRes::getShellPublishId, item -> item, (left, right) -> left));
                if (shellMap.isEmpty()) {
                    taskVoPageVo = new PageVo<>(0, Collections.EMPTY_LIST);
                } else {
                    IPage<ShellPublish> shellPublishIPage = shellPublishService.online(crudDto.getPayload(), Constant.BATCH, shellMap.keySet(), crudDto.getPageNo(), crudDto.getPageSize());
                    Map<Long, EtlRun> latestRunMap = etlRunService.latestByShellPublishIds(shellMap.keySet()).stream()
                            .collect(Collectors.toMap(EtlRun::getShellPublishId, item -> item, (left, right) -> left));
                    List<TaskVo> taskVos = shellPublishIPage.getRecords().stream().map(shellPublish -> {
                        CronTriggerRes cronTriggerRes = shellMap.get(shellPublish.getId());
                        if (cronTriggerRes == null) {
                            return null;
                        }
                        TaskVo taskVo = new TaskVo();
                        taskVo.setName(shellPublish.getName());
                        taskVo.setDescription(shellPublish.getDescription());
                        taskVo.setCron(cronTriggerRes.getCron());
                        taskVo.setNextFireTime(cronTriggerRes.getNextFireTime());
                        taskVo.setPreviousFireTime(cronTriggerRes.getPreviousFireTime());
                        taskVo.setStartTime(cronTriggerRes.getStartTime());
                        taskVo.setState(cronTriggerRes.getState());
                        taskVo.setMisfire(cronTriggerRes.getMisfire());
                        taskVo.setId(shellPublish.getId());
                        taskVo.setProjectId(shellPublish.getProjectId());
                        taskVo.setShellId(shellPublish.getShellId());
                        taskVo.setShellPublishId(shellPublish.getId());
                        EtlRun latestRun = latestRunMap.get(shellPublish.getId());
                        if (latestRun != null) {
                            taskVo.setLastRunStatus(latestRun.getStatus());
                            taskVo.setLastRunStartTime(toDate(latestRun.getStartTime()));
                            taskVo.setLastRunEndTime(toDate(latestRun.getEndTime()));
                            taskVo.setLastRunErrorMessage(latestRun.getErrorMessage());
                        }
                        taskVo.setDependencyShells(dependencyShellVos(shellPublish));
                        return taskVo;
                    }).filter(Objects::nonNull).collect(Collectors.toList());
                    taskVoPageVo = new PageVo<>(shellPublishIPage.getTotal(), taskVos);
                }
            return ResponseEntity.ok(taskVoPageVo);
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @PostMapping("/task/streaming")
    public ResponseEntity<?> runningStreamingTasks(@RequestBody CrudDto crudDto) {
        List<Long> projectIdList = permissionQueryService.readableProjectIds();
        if (!projectIdList.isEmpty()) {
            IPage<RunningProcess> runningProcessIPage = runningProcessService.page(projectIdList, Constant.STREAMING, crudDto.getPayload(), crudDto.getPageNo(), crudDto.getPageSize());
            List<TaskVo> taskVos = runningProcessIPage.getRecords().stream().map(runningProcess -> {
                TaskVo taskVo = new TaskVo();
                taskVo.setName(runningProcess.getInstanceName());
                taskVo.setStartTime(Date.from(runningProcess.getCreateTime().atZone(ZoneId.systemDefault()).toInstant()));
                taskVo.setId(runningProcess.getShellPublishId());
                taskVo.setProjectId(runningProcess.getProjectId());
                taskVo.setShellId(runningProcess.getShellId());
                taskVo.setShellPublishId(runningProcess.getShellPublishId());
                taskVo.setRunningProcessId(runningProcess.getId());
                taskVo.setInstanceId(runningProcess.getInstanceId());
                taskVo.setState("RUNNING");
                ShellPublish shellPublish = shellPublishService.activeById(runningProcess.getShellPublishId());
                taskVo.setDependencyShells(dependencyShellVos(shellPublish));
                return taskVo;
            }).collect(Collectors.toList());
            PageVo<TaskVo> taskVoPageVo = new PageVo<>(runningProcessIPage.getTotal(), taskVos);
            return ResponseEntity.ok(taskVoPageVo);
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#shellPublishDto.id", privilege = ResourcePrivilege.WRITE, resolver = ShellPublishProjectPermissionResolver.class)
    @PostMapping("/task/streaming/stop")
    public ResponseEntity<?> stopStreaming(@RequestBody ShellPublishDto shellPublishDto) {
        ShellPublish persisted = shellPublishService.activeById(shellPublishDto.getId());
        if (persisted == null) {
            return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
        }
        RunningProcess runningProcess = runningProcessService.shellPublishId(persisted.getId());
        if (runningProcess != null) {
            EtlRun etlRun = etlRunService.runningByProcessId(runningProcess.getId());
            WorkerControlMessage stopCommand = stopCommand(runningProcess, etlRun);
            if (stopCommand != null) {
                workerControlQueue.publish(stopCommand);
            }
        }
        offlinePublishedTask(persisted);
        return ResponseEntity.ok().build();
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#historyDto.shellPublishId", resolver = ShellPublishProjectPermissionResolver.class)
    @PostMapping("/task/streaming/history")
    public ResponseEntity<?> streamingHistory(@RequestBody EtlRunHistoryDto historyDto) {
        return etlRunHistory(historyDto, EtlRun.RUN_TYPE_STREAMING);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#historyDto.shellPublishId", resolver = ShellPublishProjectPermissionResolver.class)
    @PostMapping("/task/batch/history")
    public ResponseEntity<?> runningProcesses(@RequestBody EtlRunHistoryDto historyDto) {
        return etlRunHistory(historyDto, null);
    }

    private ResponseEntity<?> etlRunHistory(EtlRunHistoryDto historyDto, String runType) {
        ShellPublish persisted = shellPublishService.activeById(historyDto.getShellPublishId());
        if (persisted != null) {
            LocalDate begin = null;
            if (StringUtils.hasLength(historyDto.getBeginTime())) {
                begin = LocalDate.parse(historyDto.getBeginTime());
            }
            LocalDate end = null;
            if (StringUtils.hasLength(historyDto.getEndTime())) {
                end = LocalDate.parse(historyDto.getEndTime());
            }
            IPage<EtlRun> page = etlRunService.allByShellPublish(historyDto.getShellPublishId(), begin, end, historyDto.getPageNo(), historyDto.getPageSize(), runType);
            PageVo<EtlRunHistoryVo> etlRunPageVo = new PageVo<>(page.getTotal(), page.getRecords().stream().map(this::toHistoryVo).collect(Collectors.toList()));
            return ResponseEntity.ok(etlRunPageVo);
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    private List<TaskDependencyShellVo> dependencyShellVos(ShellPublish shellPublish) {
        if (shellPublish == null) {
            return Collections.emptyList();
        }
        Set<Long> shellPublishIds = new LinkedHashSet<>();
        shellPublishIds.add(shellPublish.getId());
        if (StringUtils.hasLength(shellPublish.getReference())) {
            Arrays.stream(shellPublish.getReference().split(","))
                    .filter(StringUtils::hasLength)
                    .map(Long::parseLong)
                    .forEach(shellPublishIds::add);
        }
        List<ShellPublish> shellPublishes = shellPublishService.listByIds(shellPublishIds);
        Map<Long, ShellPublish> shellPublishMap = shellPublishes.stream().collect(Collectors.toMap(ShellPublish::getId, item -> item));
        List<Long> shellIds = shellPublishes.stream().map(ShellPublish::getShellId).filter(Objects::nonNull).distinct().collect(Collectors.toList());
        Map<Long, Shell> shellMap = shellIds.isEmpty()
                ? Collections.emptyMap()
                : shellService.listByIds(shellIds).stream().collect(Collectors.toMap(Shell::getId, item -> item));
        return shellPublishIds.stream()
                .map(shellPublishMap::get)
                .filter(Objects::nonNull)
                .map(item -> {
                    TaskDependencyShellVo dependencyShellVo = new TaskDependencyShellVo();
                    dependencyShellVo.setId(item.getId());
                    dependencyShellVo.setShellId(item.getShellId());
                    dependencyShellVo.setName(item.getName());
                    Shell shell = shellMap.get(item.getShellId());
                    if (shell != null) {
                        dependencyShellVo.setCategory(shell.getCategory());
                    }
                    return dependencyShellVo;
                }).collect(Collectors.toList());
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#shellPublishDto.id", privilege = ResourcePrivilege.WRITE, resolver = ShellPublishProjectPermissionResolver.class)
    @PostMapping("/task/pause")
    public ResponseEntity<?> pause(@RequestBody ShellPublishDto shellPublishDto) {
        ShellPublish persisted = shellPublishService.activeById(shellPublishDto.getId());
        if (persisted != null) {
            TaskReq taskReq = taskReq(persisted);
            scheduleService.pause(taskReq);
            return ResponseEntity.ok().build();
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#shellPublishDto.id", privilege = ResourcePrivilege.WRITE, resolver = ShellPublishProjectPermissionResolver.class)
    @PostMapping("/task/resume")
    public ResponseEntity<?> resume(@RequestBody ShellPublishDto shellPublishDto) {
        ShellPublish persisted = shellPublishService.activeById(shellPublishDto.getId());
        if (persisted != null) {
            TaskReq taskReq = taskReq(persisted);
            scheduleService.resume(taskReq);
            return ResponseEntity.ok().build();
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#shellPublishDto.id", privilege = ResourcePrivilege.WRITE, resolver = ShellPublishProjectPermissionResolver.class)
    @PostMapping("/task/stop")
    public ResponseEntity<?> stop(@RequestBody ShellPublishDto shellPublishDto) {
        ShellPublish persisted = shellPublishService.activeById(shellPublishDto.getId());
        if (persisted != null) {
            shellPublishService.stop(persisted);
            return ResponseEntity.ok().build();
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#shellPublishDto.id", privilege = ResourcePrivilege.WRITE, resolver = ShellPublishProjectPermissionResolver.class)
    @PostMapping("/task/modify")
    public ResponseEntity<?> modify(@RequestBody ShellPublishDto shellPublishDto) {
        ShellPublish persisted = shellPublishService.activeById(shellPublishDto.getId());
        if (persisted != null) {
            TaskReq taskReq = new TaskReq();
            taskReq.setGroup(persisted.getProjectId().toString());
            taskReq.setId(persisted.getTaskId());
            taskReq.setCron(shellPublishDto.getCron());
            taskReq.setMisfire(shellPublishDto.getMisfire());
            try {
                scheduleService.modify(taskReq);
                return ResponseEntity.ok().build();
            } catch (SchedulerException e) {
                return ApiResponses.internalError(Constant.EXCEPTION_ADD_SCHEDULE);
            }
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#id", resolver = EtlRunProjectPermissionResolver.class)
    @GetMapping("/task/batch/logs/{id}")
    public ResponseEntity<?> batchLogs(@PathVariable("id") Long id) {
        return etlRunLogs(id);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#id", resolver = EtlRunProjectPermissionResolver.class)
    @GetMapping("/task/streaming/logs/{id}")
    public ResponseEntity<?> streamingLogs(@PathVariable("id") Long id) {
        return etlRunLogs(id);
    }

    private ResponseEntity<?> etlRunLogs(Long id) {
        EtlRun etlRun = etlRunService.getById(id);
        if (etlRun == null) {
            return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
        }
        ShellPublish persisted = shellPublishService.activeById(etlRun.getShellPublishId());
        if (persisted != null) {
            return taskLogStorageService.findByEtlRunId(etlRun.getId())
                    .map(TaskLogRecord::getContent)
                    .<ResponseEntity<?>>map(ResponseEntity::ok)
                    .orElseGet(() -> ResponseEntity.ok(missingLogMessage(etlRun)));
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    private String missingLogMessage(EtlRun etlRun) {
        if (StringUtils.hasLength(etlRun.getErrorMessage())) {
            return etlRun.getErrorMessage();
        }
        if (EtlRun.STATUS_RUNNING.equals(etlRun.getStatus())) {
            return "日志正在采集中";
        }
        return "日志不存在";
    }

    private TaskReq taskReq(ShellPublish shellPublish) {
        TaskReq taskReq = new TaskReq();
        taskReq.setGroup(shellPublish.getProjectId().toString());
        taskReq.setId(shellPublish.getTaskId());
        return taskReq;
    }

    private EtlRunHistoryVo toHistoryVo(EtlRun etlRun) {
        EtlRunHistoryVo vo = new EtlRunHistoryVo();
        vo.setId(etlRun.getId());
        vo.setProjectId(etlRun.getProjectId());
        vo.setShellId(etlRun.getShellId());
        vo.setShellPublishId(etlRun.getShellPublishId());
        vo.setScheduleTaskId(etlRun.getScheduleTaskId());
        vo.setQuartzFireTime(etlRun.getQuartzFireTime());
        vo.setDispatchTime(etlRun.getDispatchTime());
        vo.setBeginTime(etlRun.getStartTime());
        vo.setEndTime(etlRun.getEndTime());
        vo.setStatus(etlRun.getStatus());
        vo.setWorkerId(etlRun.getWorkerId());
        vo.setInstanceId(etlRun.getInstanceId());
        vo.setRunningProcessId(etlRun.getRunningProcessId());
        vo.setLogChannelId(etlRun.getLogChannelId());
        vo.setErrorMessage(etlRun.getErrorMessage());
        return vo;
    }

    private Date toDate(LocalDateTime time) {
        return time == null ? null : Date.from(time.atZone(ZoneId.systemDefault()).toInstant());
    }

    private void offlinePublishedTask(ShellPublish persisted) {
        List<ShellPublish> deployedShellPublishes = new ArrayList<>(0);
        String reference = persisted.getReference();
        if (StringUtils.hasLength(reference)) {
            List<Long> referenceIds = Arrays.stream(reference.split(",")).map(Long::parseLong).collect(Collectors.toList());
            deployedShellPublishes.addAll(shellPublishService.listByIds(referenceIds));
        }
        deployedShellPublishes.add(persisted);
        deployedShellPublishes.forEach(deployed -> deployed.setProd(Constant.INACTIVE));
        shellPublishService.updateBatchById(deployedShellPublishes);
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

//    @GetMapping("/task/batch/log/{id}/{channelId}")
//    public ResponseEntity<JobLogVo> batchLog(@PathVariable("id") Long id, @PathVariable("channelId") String channelId, Principal principal) {
//        User loginUser = userService.one(principal.getName());
//        ShellPublish sp = shellPublishService.one(id);
//        if (sp.getShell().getProject().getUsers().contains(loginUser)) {
//            List<JobLogVo> jobLogs = logService.jobLog(Arrays.asList(channelId));
//            if (!jobLogs.isEmpty()) {
//                return ResponseEntity.ok(jobLogs.get(0));
//            }
//            return ResponseEntity.status(Constant.EXCEPTION_NOT_FOUNT).build();
//        }
//        return ResponseEntity.status(Constant.EXCEPTION_UNAUTHORIZED).build();
//    }
//
//    @GetMapping("/task/streaming/log/{id}")
//    public ResponseEntity<String> streamingLog(@PathVariable("id") Long id, Principal principal) {
//        User loginUser = userService.one(principal.getName());
//        ShellPublish existed = shellPublishService.one(id);
//        if (existed.getShell().getProject().getUsers().contains(loginUser)) {
//            List<String> logChannelIds = shellPublishLogService.allByShellPublish(existed.getId()).stream().map(shellPublishLog -> shellPublishLog.getLogChannelId()).collect(Collectors.toList());
//            StringBuilder builder = new StringBuilder();
//            List<TransformLogVo> transformLogs = logService.transformLog(logChannelIds);
//            transformLogs.forEach(log -> builder.append(log.getLogField()));
//            return ResponseEntity.ok(builder.toString());
//        }
//        return ResponseEntity.status(Constant.EXCEPTION_UNAUTHORIZED).build();
//    }
}
