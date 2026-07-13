package com.nxin.framework.service.task;

import com.nxin.framework.entity.basic.Ftp;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.service.basic.FtpService;
import com.nxin.framework.service.io.LocalScriptService;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.Result;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.logging.FileLoggingEventListener;
import org.pentaho.di.core.logging.KettleLogStore;
import org.pentaho.di.core.logging.LogLevel;
import org.pentaho.di.core.logging.LoggingObjectType;
import org.pentaho.di.core.logging.SimpleLoggingObject;
import org.pentaho.di.job.Job;
import org.pentaho.di.job.DelegationAdapter;
import org.pentaho.di.job.JobConfiguration;
import org.pentaho.di.job.JobExecutionConfiguration;
import org.pentaho.di.job.JobMeta;
import org.pentaho.di.trans.Trans;
import org.pentaho.di.trans.TransAdapter;
import org.pentaho.di.trans.TransExecutionConfiguration;
import org.pentaho.di.trans.step.StepInterface;
import org.pentaho.di.trans.step.StepMetaDataCombi;
import org.pentaho.di.trans.step.StepStatus;
import org.pentaho.di.www.CarteObjectEntry;
import org.pentaho.di.www.CarteSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class KettleRuntimeJobService {
    private final LocalScriptService localScriptService;
    private final FtpService ftpService;
    private final String productionDir;
    private final String logDir;

    public KettleRuntimeJobService(
            LocalScriptService localScriptService,
            FtpService ftpService,
            @Value("${production.dir}") String productionDir,
            @Value("${log.dir}") String logDir) {
        this.localScriptService = localScriptService;
        this.ftpService = ftpService;
        this.productionDir = productionDir;
        this.logDir = logDir;
    }

    public RuntimeJobHandle start(RuntimeJobRequest request) throws Exception {
        materializePrivateKeys(request.projectId(), request.rootPath());
        materializeDirectories(request.attachmentOrDownloadDirList());
        String entryJobPath = materializeScripts(request);
        if (!StringUtils.hasLength(entryJobPath)) {
            throw new IllegalStateException("Entry job XML not found for shell " + request.shellId());
        }

        SimpleLoggingObject spoonLoggingObject = new SimpleLoggingObject("SPOON", LoggingObjectType.SPOON, null);
        spoonLoggingObject.setLogLevel(LogLevel.BASIC);
        spoonLoggingObject.setContainerObjectId(request.instanceId());
        JobExecutionConfiguration executionConfiguration = new JobExecutionConfiguration();
        executionConfiguration.setLogLevel(spoonLoggingObject.getLogLevel());
        executionConfiguration.getVariables().put(Constant.SHELL_STORAGE_DIR, productionShellStorageDir(request.rootPath()));

        JobMeta jobMeta = new JobMeta(entryJobPath, null);
        JobConfiguration jobConfiguration = new JobConfiguration(jobMeta, executionConfiguration);
        Job job = new Job(null, jobMeta, spoonLoggingObject);
        job.injectVariables(jobConfiguration.getJobExecutionConfiguration().getVariables());
        job.setGatheringMetrics(true);
        List<Map<String, Object>> stepInfos = Collections.synchronizedList(new ArrayList<>());
        job.addDelegationListener(new DelegationAdapter() {
            @Override
            public void transformationDelegationStarted(Trans delegatedTrans, TransExecutionConfiguration transExecutionConfiguration) {
                delegatedTrans.addTransListener(new TransAdapter() {
                    @Override
                    public void transFinished(Trans trans) {
                        stepInfos.addAll(stepInfos(trans));
                    }
                });
            }
        });

        FileLoggingEventListener loggingEventListener = new FileLoggingEventListener(
                job.getLogChannelId(),
                logDir + job.getLogChannelId() + ".out",
                true);
        Constant.logMapping.put(request.instanceId(), loggingEventListener);
        KettleLogStore.getAppender().addLoggingEventListener(loggingEventListener);
        CarteSingleton.getInstance().getJobMap().addJob(job.getJobMeta().getName(), request.instanceId(), job, jobConfiguration);
        job.start();
        return new RuntimeJobHandle(request.instanceId(), job, stepInfos);
    }

    private List<Map<String, Object>> stepInfos(Trans trans) {
        List<Map<String, Object>> stepInfos = new ArrayList<>();
        List<StepInterface> steps = new ArrayList<>();
        for (StepMetaDataCombi stepMetaDataCombi : trans.getSteps()) {
            steps.add(stepMetaDataCombi.step);
        }
        for (StepInterface step : steps) {
            StepStatus stepStatus = new StepStatus(step);
            String[] fields = stepStatus.getPeekFields();
            Map<String, Object> stepInfo = new HashMap<>();
            stepInfo.put("stepName", stepStatus.getStepname());
            stepInfo.put("stepCopy", fields[0]);
            stepInfo.put("totalLinesRead", fields[1]);
            stepInfo.put("totalLinesWritten", fields[2]);
            stepInfo.put("totalLinesInput", fields[3]);
            stepInfo.put("totalLinesOutput", fields[4]);
            stepInfo.put("totalLinesUpdated", fields[5]);
            stepInfo.put("totalLinesRejected", fields[6]);
            stepInfo.put("totalErrors", fields[7]);
            stepInfo.put("second", fields[9]);
            stepInfo.put("speed", fields[10]);
            stepInfos.add(stepInfo);
        }
        return stepInfos;
    }

    public void cleanup(String instanceId) {
        Job job = CarteSingleton.getInstance().getJobMap().findJob(instanceId);
        if (job != null) {
            CarteObjectEntry carteObjectEntry = CarteSingleton.getInstance().getJobMap().getFirstCarteObjectEntry(job.getObjectName());
            CarteSingleton.getInstance().getJobMap().removeJob(carteObjectEntry);
        }
        closeLogging(instanceId);
    }

    public void closeLogging(String instanceId) {
        FileLoggingEventListener fileLoggingEventListener = Constant.logMapping.remove(instanceId);
        if (fileLoggingEventListener != null) {
            KettleLogStore.getAppender().removeLoggingEventListener(fileLoggingEventListener);
            try {
                fileLoggingEventListener.close();
            } catch (KettleException e) {
                log.error(e.getMessage(), e);
            }
        }
    }

    public boolean hasRunningInstance(String instanceId) {
        if (!StringUtils.hasLength(instanceId)) {
            return false;
        }
        Job job = CarteSingleton.getInstance().getJobMap().findJob(instanceId);
        if (job != null && !job.isFinished() && !job.isStopped()) {
            return true;
        }
        for (CarteObjectEntry entry : CarteSingleton.getInstance().getTransformationMap().getTransformationObjects()) {
            if (entry.getId().equals(instanceId)) {
                Trans trans = CarteSingleton.getInstance().getTransformationMap().getTransformation(entry);
                return trans != null && !trans.isFinishedOrStopped();
            }
        }
        return false;
    }

    private void materializePrivateKeys(Long projectId, String rootPath) throws Exception {
        List<Ftp> ftps = ftpService.all(projectId, "SFTP");
        for (Ftp ftp : ftps) {
            if (ftp.getUsePrivateKey()) {
                String sshFilePath = productionDir.concat(rootPath).concat(Constant.SSH_PATH).concat(File.separator).concat(String.valueOf(projectId));
                File sshFileFolder = new File(sshFilePath);
                if (!sshFileFolder.exists()) {
                    sshFileFolder.mkdirs();
                }
                File ssh = new File(sshFilePath.concat(File.separator).concat(ftp.getId().toString()));
                Files.write(ssh.toPath(), ftp.getPrivateKey().getBytes(Charset.defaultCharset()));
            }
        }
    }

    private void materializeDirectories(List<String> attachmentOrDownloadDirList) {
        for (String attachmentOrDownloadDir : attachmentOrDownloadDirList) {
            File folder = new File(attachmentOrDownloadDir);
            if (!folder.exists()) {
                folder.mkdirs();
            }
        }
    }

    private String materializeScripts(RuntimeJobRequest request) {
        String entryJobPath = null;
        for (Map<String, String> scriptXml : request.scriptXmlList()) {
            String path = localScriptService.createScriptFile(productionShellStorageDir(request.rootPath()), scriptXml);
            if ((request.shellId() + Constant.DOT + Constant.JOB_SUFFIX).equals(scriptXml.get("name"))) {
                entryJobPath = path;
            }
        }
        return entryJobPath;
    }

    private String productionShellStorageDir(String rootPath) {
        return stripTrailingSeparator(productionDir + rootPath);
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

    public record RuntimeJobRequest(
            Long shellId,
            Long projectId,
            String rootPath,
            String instanceId,
            List<Map<String, String>> scriptXmlList,
            List<String> attachmentOrDownloadDirList) {
    }

    public static final class RuntimeJobHandle {
        private final String instanceId;
        private final Job job;
        private final List<Map<String, Object>> stepInfos;

        private RuntimeJobHandle(String instanceId, Job job, List<Map<String, Object>> stepInfos) {
            this.instanceId = instanceId;
            this.job = job;
            this.stepInfos = stepInfos;
        }

        public String instanceId() {
            return instanceId;
        }

        public String jobName() {
            return job.getJobMeta().getName();
        }

        public String objectName() {
            return job.getName();
        }

        public String logChannelId() {
            return job.getLogChannelId();
        }

        public void waitUntilFinished() {
            job.waitUntilFinished();
        }

        public int errors() {
            return job.getErrors();
        }

        public boolean failed() {
            Result result = job.getResult();
            return errors() > 0 || (result != null && (!result.getResult() || result.getNrErrors() > 0));
        }

        public String logText() {
            return job.getResult() == null ? "" : job.getResult().getLogText();
        }

        public List<Map<String, Object>> stepInfos() {
            synchronized (stepInfos) {
                return new ArrayList<>(stepInfos);
            }
        }
    }
}
