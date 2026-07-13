package com.nxin.framework.controller.kettle;

import com.nxin.framework.dto.CrudDto;
import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.entity.kettle.RunningProcess;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.entity.task.EtlRun;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.event.JobExecuteEvent;
import com.nxin.framework.event.TransformExecuteEvent;
import com.nxin.framework.exception.ConvertException;
import com.nxin.framework.exception.XmlParseException;
import com.nxin.framework.message.sender.SenderUtils;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.security.permission.ResourcePrivilege;
import com.nxin.framework.security.permission.ShellProjectPermissionResolver;
import com.nxin.framework.service.kettle.KettleGeneratorService;
import com.nxin.framework.service.kettle.JobFieldPreviewService;
import com.nxin.framework.service.kettle.RunningProcessService;
import com.nxin.framework.service.kettle.ShellService;
import com.nxin.framework.service.kettle.StepFieldPreviewService;
import com.nxin.framework.service.kettle.options.KettleOptionCatalogService;
import com.nxin.framework.service.task.EtlRunService;
import com.nxin.framework.util.ApiResponses;
import lombok.extern.slf4j.Slf4j;
import org.json.simple.JSONObject;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.logging.LogLevel;
import org.pentaho.di.core.logging.LoggingObjectType;
import org.pentaho.di.core.logging.SimpleLoggingObject;
import org.pentaho.di.job.Job;
import org.pentaho.di.job.JobConfiguration;
import org.pentaho.di.job.JobExecutionConfiguration;
import org.pentaho.di.job.JobMeta;
import org.pentaho.di.trans.Trans;
import org.pentaho.di.trans.TransConfiguration;
import org.pentaho.di.trans.TransExecutionConfiguration;
import org.pentaho.di.trans.TransMeta;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.http.ResponseEntity;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.List;
import java.util.UUID;


@SaCheckPermission(value = {"ROOT", "DESIGNER"}, mode = SaMode.OR)
@Slf4j
@RestController
@RequestMapping("/design")
public class DesignController {
    @Autowired
    private KettleGeneratorService kettleGeneratorService;
    @Autowired
    private ShellService shellService;
    @Autowired
    private RunningProcessService runningProcessService;
    @Autowired
    private JobFieldPreviewService jobFieldPreviewService;
    @Autowired
    private StepFieldPreviewService stepFieldPreviewService;
    @Autowired
    private KettleOptionCatalogService kettleOptionCatalogService;
    @Autowired
    private ApplicationContext applicationContext;
    @Autowired
    private EtlRunService etlRunService;
    @Value("${dev.dir}")
    private String devDir;

    private final static long EXP_TRANS_STEP_PERF_CAP_DELAY = 250; // 性能捕获时间间隔ms
    private final static String STEP_PERFORMANCE_CAPTURING_SIZE_LIMIT = "-1"; // 不设置性能捕获容量的上限

    @GetMapping("/kettle-options")
    public ResponseEntity<Map<String, List<KettleOptionItem>>> kettleOptions() {
        return ResponseEntity.ok(kettleOptionCatalogService.catalog());
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#shell.id", privilege = ResourcePrivilege.WRITE, resolver = ShellProjectPermissionResolver.class)
    @PostMapping("/step-fields")
    public ResponseEntity<?> stepFields(@RequestBody Shell shell) throws KettleException {
        Shell existed = shellService.activeById(shell.getId());
        if (existed == null) {
            return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
        }
        existed.setContent(shell.getContent());
        return ResponseEntity.ok(stepFieldPreviewService.preview(existed));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#shell.id", privilege = ResourcePrivilege.WRITE, resolver = ShellProjectPermissionResolver.class)
    @PostMapping("/job-entry-fields")
    public ResponseEntity<?> jobEntryFields(@RequestBody Shell shell) {
        Shell existed = shellService.activeById(shell.getId());
        if (existed == null) {
            return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
        }
        existed.setContent(shell.getContent());
        return ResponseEntity.ok(jobFieldPreviewService.preview(existed));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#shell.id", privilege = ResourcePrivilege.WRITE, resolver = ShellProjectPermissionResolver.class)
    @PostMapping("/execute/{destination}")
    public ResponseEntity<?> execute(@PathVariable("destination") String destination, @RequestBody Shell shell) throws IOException, KettleException {
        Shell existed = shellService.activeById(shell.getId());
        if (existed != null) {
            existed.setContent(shell.getContent());
            String id = UUID.randomUUID().toString();
            RunningProcess runningProcess = new RunningProcess();
            runningProcess.setProd("0");
            runningProcess.setOwner(Constant.OWNER_DESIGNER);
            runningProcess.setProjectId(existed.getProjectId());
            runningProcess.setShellId(existed.getId());
            runningProcess.setInstanceId(id);
            existed.setProjectId(existed.getProjectId());
            SimpleLoggingObject spoonLoggingObject = new SimpleLoggingObject("SPOON", LoggingObjectType.SPOON, null);
            spoonLoggingObject.setContainerObjectId(id);
            if (Constant.TRANSFORM.equals(existed.getCategory())) {
                TransExecutionConfiguration transExecutionConfiguration = new TransExecutionConfiguration();
                transExecutionConfiguration.setLogLevel(LogLevel.BASIC);
                transExecutionConfiguration.getVariables().put(Constant.SHELL_STORAGE_DIR, debugShellStorageDir());
                Map<String, Object> transMap;
                try {
                    transMap = kettleGeneratorService.getTransMeta(existed, false);
                } catch (XmlParseException e) {
                    return ApiResponses.badRequest(Constant.EXCEPTION_XML_PARSE);
                } catch (ConvertException e) {
                    return ApiResponses.internalError(Constant.EXCEPTION_PLUGIN_CONVERT, e.getMessage());
                }
                TransMeta transMeta = (TransMeta) transMap.get("transMeta");
                transMeta.setCapturingStepPerformanceSnapShots(true);
                transMeta.setStepPerformanceCapturingDelay(EXP_TRANS_STEP_PERF_CAP_DELAY);
                transMeta.setStepPerformanceCapturingSizeLimit(STEP_PERFORMANCE_CAPTURING_SIZE_LIMIT);
                TransConfiguration transConfiguration = new TransConfiguration(transMeta, transExecutionConfiguration);
                spoonLoggingObject.setLogLevel(transExecutionConfiguration.getLogLevel());
                Trans trans = new Trans(transMeta, spoonLoggingObject);
                trans.injectVariables(transConfiguration.getTransExecutionConfiguration().getVariables());
//                    transMeta.getXML();
                runningProcess.setInstanceName(trans.getName());
                runningProcess.setCategory(Constant.TRANSFORM);
                runningProcess.setVersion(1);
                runningProcess.setEtlRunId(createDesignEtlRun(existed).getId());
                runningProcessService.save(runningProcess);
                etlRunService.markDispatched(runningProcess.getEtlRunId(), LocalDateTime.now());
                TransformExecuteEvent transformExecuteEvent = new TransformExecuteEvent(destination, runningProcess, trans, transConfiguration);
                applicationContext.publishEvent(transformExecuteEvent);
                return ResponseEntity.ok().build();
            } else if (Constant.JOB.equals(existed.getCategory())) {
                JobExecutionConfiguration jobExecutionConfiguration = new JobExecutionConfiguration();
                jobExecutionConfiguration.setLogLevel(LogLevel.BASIC);
                jobExecutionConfiguration.getVariables().put(Constant.SHELL_STORAGE_DIR, debugShellStorageDir());
                Map<String, Object> jobMap;
                try {
                    jobMap = kettleGeneratorService.getJobMeta(existed, false);
                } catch (XmlParseException e) {
                    return ApiResponses.badRequest(Constant.EXCEPTION_XML_PARSE);
                } catch (ConvertException e) {
                    return ApiResponses.internalError(Constant.EXCEPTION_PLUGIN_CONVERT, e.getMessage());
                }
                JobMeta jobMeta = (JobMeta) jobMap.get("jobMeta");
                JobConfiguration jobConfiguration = new JobConfiguration(jobMeta, jobExecutionConfiguration);
                spoonLoggingObject.setContainerObjectId(id);
                spoonLoggingObject.setLogLevel(jobExecutionConfiguration.getLogLevel());
                jobMeta.getXML();
                Job job = new Job(null, jobMeta, spoonLoggingObject);
                job.injectVariables(jobConfiguration.getJobExecutionConfiguration().getVariables());
                runningProcess.setInstanceName(job.getName());
                runningProcess.setCategory(Constant.JOB);
                runningProcess.setVersion(1);
                runningProcess.setEtlRunId(createDesignEtlRun(existed).getId());
                runningProcessService.save(runningProcess);
                etlRunService.markDispatched(runningProcess.getEtlRunId(), LocalDateTime.now());
                JobExecuteEvent jobExecuteEvent = new JobExecuteEvent(destination, runningProcess, job, jobConfiguration);
                applicationContext.publishEvent(jobExecuteEvent);
                return ResponseEntity.ok().build();
            } else {
                return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
            }
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    private String debugShellStorageDir() {
        return stripTrailingSeparator(devDir);
    }

    private EtlRun createDesignEtlRun(Shell shell) {
        return etlRunService.createDispatching(
                shell.getProjectId(),
                shell.getId(),
                null,
                null,
                LocalDateTime.now(),
                EtlRun.RUN_TYPE_DESIGN);
    }

    private String stripTrailingSeparator(String path) {
        if (path == null) {
            return "";
        }
        while (path.endsWith("/") || path.endsWith("\\")) {
            path = path.substring(0, path.length() - 1);
        }
        return path;
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#crudDto.id", privilege = ResourcePrivilege.WRITE, resolver = ShellProjectPermissionResolver.class)
    @PostMapping("/stop")
    public ResponseEntity<?> stop(@RequestBody CrudDto crudDto) {
        Shell existed = shellService.activeById(crudDto.getId());
        if (existed != null) {
            try {
                JSONObject jsonObject = new JSONObject();
                jsonObject.put("category", existed.getCategory());
                jsonObject.put("name", existed.getName());
                jsonObject.put("instanceId", crudDto.getPayload());
                SenderUtils.getSender().send(Constant.TOPIC_DESIGNER_SHUTDOWN, jsonObject.toJSONString());
                return ResponseEntity.ok().build();
            } catch (NullPointerException e) {
                return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
            }
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }
}
