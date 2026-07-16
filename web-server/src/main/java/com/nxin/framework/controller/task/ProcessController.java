package com.nxin.framework.controller.task;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nxin.framework.converter.bean.BeanConverter;
import com.nxin.framework.converter.bean.task.RunningProcessConverter;
import com.nxin.framework.dto.CrudDto;
import com.nxin.framework.entity.kettle.RunningProcess;
import com.nxin.framework.entity.task.EtlRun;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.message.WorkerControlMessage;
import com.nxin.framework.message.WorkerControlQueue;
import com.nxin.framework.security.permission.PermissionQueryService;
import com.nxin.framework.security.permission.ProcessProjectPermissionResolver;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.security.permission.ResourcePrivilege;
import com.nxin.framework.service.kettle.RunningProcessService;
import com.nxin.framework.service.kettle.ShellPublishService;
import com.nxin.framework.service.task.EtlRunService;
import com.nxin.framework.util.ApiResponses;
import com.nxin.framework.vo.PageVo;
import com.nxin.framework.vo.task.RunningProcessVo;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@SaCheckPermission(value = {"ROOT", "BATCH", "STREAMING", "PROCESS"}, mode = SaMode.OR)
@RestController
public class ProcessController {
    @Autowired
    private ShellPublishService shellPublishService;
    @Autowired
    private EtlRunService etlRunService;
    @Autowired
    private RunningProcessService runningProcessService;
    @Autowired
    private PermissionQueryService permissionQueryService;
    @Autowired
    private WorkerControlQueue workerControlQueue;
    @Value("${etl.run.heartbeat-timeout-minutes:5}")
    private long heartbeatTimeoutMinutes;

    private static final BeanConverter<RunningProcessVo, RunningProcess> runningProcessConverter = new RunningProcessConverter();

    @PostMapping("/process/running")
    public ResponseEntity<?> running(@RequestBody CrudDto crudDto) {
        List<Long> projectIdList = permissionQueryService.readableProjectIds();
        if (projectIdList.isEmpty()) {
            return ResponseEntity.ok(new PageVo<>(0, Collections.emptyList()));
        }
        IPage<RunningProcess> runningProcessIPage = runningProcessService.page(projectIdList, null, crudDto.getPayload(), crudDto.getPageNo(), crudDto.getPageSize());
        List<RunningProcessVo> runningProcessVos = runningProcessConverter.convert(runningProcessIPage.getRecords());
        PageVo<RunningProcessVo> pageVo = new PageVo<>(runningProcessIPage.getTotal(), runningProcessVos);
        return ResponseEntity.ok(pageVo);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#crudDto.id", privilege = ResourcePrivilege.WRITE, resolver = ProcessProjectPermissionResolver.class)
    @PostMapping("/process/shutdown")
    public ResponseEntity<?> shutdown(@RequestBody CrudDto crudDto) {
        RunningProcess runningProcess = runningProcessService.getById(crudDto.getId());
        if (runningProcess == null || runningProcess.getShellPublishId() == null || shellPublishService.activeById(runningProcess.getShellPublishId()) == null) {
            return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
        }
        EtlRun etlRun = etlRunService.runningByProcessId(runningProcess.getId());
        LocalDateTime heartbeatBefore = LocalDateTime.now().minusMinutes(heartbeatTimeoutMinutes);
        if (etlRunService.heartbeatTimedOut(etlRun, heartbeatBefore)) {
            etlRunService.markTimeout(etlRun.getId(), "Worker heartbeat timed out before shutdown request");
            runningProcessService.delete(runningProcess);
            return ResponseEntity.ok(Map.of(
                    "status", EtlRun.STATUS_TIMEOUT,
                    "message", "Worker 已失联，已按超时处理"));
        }
        if (etlRun == null || !StringUtils.hasLength(etlRun.getWorkerId())) {
            return ResponseEntity.ok(Map.of(
                    "status", "UNCONFIRMED",
                    "message", "未找到可确认的 Worker，等待心跳超时收敛"));
        }
        workerControlQueue.publish(stopCommand(runningProcess, etlRun));
        return ResponseEntity.ok(Map.of(
                "status", "SENT",
                "message", "停止请求已提交，等待 Worker 确认"));
    }

    private WorkerControlMessage stopCommand(RunningProcess runningProcess, EtlRun etlRun) {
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
}
