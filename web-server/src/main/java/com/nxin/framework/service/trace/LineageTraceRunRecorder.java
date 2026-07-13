package com.nxin.framework.service.trace;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.kettle.RunningProcess;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.entity.kettle.ShellPublish;
import com.nxin.framework.entity.lineage.LineageRelation;
import com.nxin.framework.entity.task.EtlRunStepMetric;
import com.nxin.framework.entity.trace.LineageFieldMapping;
import com.nxin.framework.entity.trace.LineageRun;
import com.nxin.framework.entity.trace.LineageRunFieldMapping;
import com.nxin.framework.entity.trace.LineageRunRelation;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.kettle.ShellMapper;
import com.nxin.framework.mapper.lineage.LineageRelationMapper;
import com.nxin.framework.mapper.task.EtlRunStepMetricMapper;
import com.nxin.framework.mapper.trace.LineageFieldMappingMapper;
import com.nxin.framework.mapper.trace.LineageRunFieldMappingMapper;
import com.nxin.framework.mapper.trace.LineageRunMapper;
import com.nxin.framework.mapper.trace.LineageRunRelationMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class LineageTraceRunRecorder {
    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_FAILED = "FAILED";

    @Autowired
    private LineageRunMapper lineageRunMapper;
    @Autowired
    private LineageRunRelationMapper lineageRunRelationMapper;
    @Autowired
    private EtlRunStepMetricMapper etlRunStepMetricMapper;
    @Autowired
    private LineageRelationMapper lineageRelationMapper;
    @Autowired
    private LineageFieldMappingMapper lineageFieldMappingMapper;
    @Autowired
    private LineageRunFieldMappingMapper lineageRunFieldMappingMapper;
    @Autowired
    private ShellMapper shellMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public LineageRun startRun(RunningProcess runningProcess, String runType) {
        LineageRun run = new LineageRun();
        run.setEtlRunId(runningProcess.getEtlRunId());
        run.setProjectId(runningProcess.getProjectId());
        run.setShellId(runningProcess.getShellId());
        run.setRootShellId(runningProcess.getShellId());
        run.setShellPublishId(runningProcess.getShellPublishId());
        run.setStatusFlag(Constant.ACTIVE);
        run.setVersion(1);
        lineageRunMapper.insert(run);
        return run;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void finishRun(LineageRun run,
                          RunningProcess runningProcess,
                          List<Map<String, Object>> stepInfos,
                          String status,
                          String message) {
        finishRun(run, runningProcess, stepInfos, status, message, true);
    }

    private void finishRun(LineageRun run,
                           RunningProcess runningProcess,
                           List<Map<String, Object>> stepInfos,
                           String status,
                           String message,
                           boolean snapshot) {
        if (run == null || run.getId() == null) {
            return;
        }
        LineageRun persisted = lineageRunMapper.selectById(run.getId());
        if (persisted == null) {
            return;
        }
        if (!snapshot) {
            return;
        }
        Map<String, Long> relationByStep = snapshotRelations(persisted);
        snapshotFieldMappings(persisted, relationByStep);
        saveStepMetrics(persisted.getEtlRunId(), stepInfos);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void success(LineageRun run, RunningProcess runningProcess, List<Map<String, Object>> stepInfos) {
        finishRun(run, runningProcess, stepInfos, STATUS_SUCCESS, null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void failed(LineageRun run, RunningProcess runningProcess, Exception exception) {
        String message = exception == null ? null : exception.getMessage();
        finishRun(run, runningProcess, Collections.emptyList(), STATUS_FAILED, message, false);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordWorkerRun(ShellPublish shellPublish,
                                String status,
                                String message,
                                List<Map<String, Object>> stepInfos) {
        recordWorkerRun(shellPublish, null, status, message, stepInfos);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordWorkerRun(ShellPublish shellPublish,
                                Long etlRunId,
                                String status,
                                String message,
                                List<Map<String, Object>> stepInfos) {
        if (shellPublish == null || shellPublish.getShellId() == null) {
            return;
        }
        if (etlRunId != null && workerRunAlreadyRecorded(etlRunId)) {
            return;
        }
        LineageRun run = new LineageRun();
        run.setEtlRunId(etlRunId);
        run.setProjectId(shellPublish.getProjectId());
        run.setShellId(shellPublish.getShellId());
        run.setRootShellId(shellPublish.getShellId());
        run.setShellPublishId(shellPublish.getId());
        run.setStatusFlag(Constant.ACTIVE);
        run.setVersion(1);
        lineageRunMapper.insert(run);
        Map<String, Long> relationByStep = snapshotRelations(run);
        snapshotFieldMappings(run, relationByStep);
    }

    private boolean workerRunAlreadyRecorded(Long etlRunId) {
        LambdaQueryWrapper<LineageRun> query = new LambdaQueryWrapper<>();
        query.eq(LineageRun::getEtlRunId, etlRunId);
        query.eq(LineageRun::getStatusFlag, Constant.ACTIVE);
        return lineageRunMapper.selectCount(query) > 0;
    }

    private Map<String, Long> snapshotRelations(LineageRun run) {
        // 收集当前 Shell 及其所有引用子 Shell 的 ID，确保能找到子 Transform 的血缘关系
        Set<Long> shellIds = new HashSet<>();
        collectReferencedShellIds(run.getShellId(), shellIds);

        LambdaQueryWrapper<LineageRelation> query = new LambdaQueryWrapper<>();
        query.eq(LineageRelation::getStatus, Constant.ACTIVE);
        query.and(wrapper -> {
            wrapper.in(LineageRelation::getShellId, shellIds)
                    .or()
                    .eq(LineageRelation::getRootShellId, run.getRootShellId());
        });
        List<LineageRelation> relations = lineageRelationMapper.selectList(query);
        Map<String, Long> relationByStep = new HashMap<>();
        for (LineageRelation relation : relations) {
            LineageRunRelation runRelation = new LineageRunRelation();
            runRelation.setLineageRunId(run.getId());
            runRelation.setLineageRelationId(relation.getId());
            runRelation.setProjectId(relation.getProjectId());
            runRelation.setShellId(relation.getShellId());
            runRelation.setRootShellId(relation.getRootShellId());
            runRelation.setSourceAssetId(relation.getSourceAssetId());
            runRelation.setTargetAssetId(relation.getTargetAssetId());
            runRelation.setStepName(relation.getStepName());
            runRelation.setStepType(relation.getStepType());
            runRelation.setRelationType(relation.getRelationType());
            runRelation.setConfidence(relation.getConfidence());
            runRelation.setEvidence(relation.getEvidence());
            runRelation.setStatusFlag(Constant.ACTIVE);
            runRelation.setVersion(1);
            lineageRunRelationMapper.insert(runRelation);
            if (StringUtils.hasLength(relation.getStepName())) {
                relationByStep.putIfAbsent(relationKey(relation.getShellId(), relation.getStepName(), relation.getTargetAssetId()), runRelation.getId());
                relationByStep.putIfAbsent(relationKey(relation.getShellId(), relation.getStepName(), relation.getSourceAssetId(), relation.getTargetAssetId()), runRelation.getId());
                relationByStep.putIfAbsent(relationKey(relation.getShellId(), relation.getStepName()), runRelation.getId());
                relationByStep.putIfAbsent(relation.getStepName(), runRelation.getId());
            }
        }
        return relationByStep;
    }

    private void snapshotFieldMappings(LineageRun run) {
        snapshotFieldMappings(run, relationByStep(run.getId()));
    }

    private void snapshotFieldMappings(LineageRun run, Map<String, Long> relationByStep) {
        Set<Long> shellIds = new HashSet<>();
        collectReferencedShellIds(run.getShellId(), shellIds);

        LambdaQueryWrapper<LineageFieldMapping> query = new LambdaQueryWrapper<>();
        query.eq(LineageFieldMapping::getStatusFlag, Constant.ACTIVE);
        query.and(wrapper -> wrapper.in(!shellIds.isEmpty(), LineageFieldMapping::getShellId, shellIds)
                .or()
                .eq(LineageFieldMapping::getRootShellId, run.getRootShellId()));
        List<LineageFieldMapping> mappings = lineageFieldMappingMapper.selectList(query);
        for (LineageFieldMapping mapping : mappings) {
            LineageRunFieldMapping runMapping = new LineageRunFieldMapping();
            runMapping.setLineageRunId(run.getId());
            runMapping.setLineageFieldMappingId(mapping.getId());
            runMapping.setLineageRunRelationId(fieldRelationId(relationByStep, mapping));
            runMapping.setProjectId(mapping.getProjectId());
            runMapping.setShellId(mapping.getShellId());
            runMapping.setRootShellId(mapping.getRootShellId());
            runMapping.setSourceAssetId(mapping.getSourceAssetId());
            runMapping.setSourceField(mapping.getSourceField());
            runMapping.setTargetAssetId(mapping.getTargetAssetId());
            runMapping.setTargetField(mapping.getTargetField());
            runMapping.setStepName(mapping.getStepName());
            runMapping.setStepType(mapping.getStepType());
            runMapping.setMappingType(mapping.getMappingType());
            runMapping.setExpression(mapping.getExpression());
            runMapping.setConfidence(mapping.getConfidence());
            runMapping.setEvidence(mapping.getEvidence());
            runMapping.setStatusFlag(Constant.ACTIVE);
            runMapping.setVersion(1);
            lineageRunFieldMappingMapper.insert(runMapping);
        }
    }

    private Map<String, Long> relationByStep(Long runId) {
        if (runId == null) {
            return Collections.emptyMap();
        }
        if (lineageRunRelationMapper == null) {
            return Collections.emptyMap();
        }
        LambdaQueryWrapper<LineageRunRelation> query = new LambdaQueryWrapper<>();
        query.eq(LineageRunRelation::getLineageRunId, runId);
        query.eq(LineageRunRelation::getStatusFlag, Constant.ACTIVE);
        List<LineageRunRelation> relations = lineageRunRelationMapper.selectList(query);
        Map<String, Long> relationByStep = new HashMap<>();
        for (LineageRunRelation relation : relations) {
            if (StringUtils.hasLength(relation.getStepName())) {
                relationByStep.putIfAbsent(relationKey(relation.getShellId(), relation.getStepName(), relation.getTargetAssetId()), relation.getId());
                relationByStep.putIfAbsent(relationKey(relation.getShellId(), relation.getStepName(), relation.getSourceAssetId(), relation.getTargetAssetId()), relation.getId());
                relationByStep.putIfAbsent(relationKey(relation.getShellId(), relation.getStepName()), relation.getId());
                relationByStep.putIfAbsent(relation.getStepName(), relation.getId());
            }
        }
        return relationByStep;
    }

    private Long fieldRelationId(Map<String, Long> relationByStep, LineageFieldMapping mapping) {
        if (mapping.getSourceAssetId() != null) {
            Long relationId = relationByStep.get(relationKey(mapping.getShellId(), mapping.getStepName(), mapping.getSourceAssetId(), mapping.getTargetAssetId()));
            if (relationId != null) {
                return relationId;
            }
        }
        return relationByStep.get(relationKey(mapping.getShellId(), mapping.getStepName(), mapping.getTargetAssetId()));
    }

    /**
     * 递归收集 Shell 通过 reference 引用的所有子 Shell ID
     */
    private void collectReferencedShellIds(Long shellId, Set<Long> collected) {
        if (shellId == null) {
            return;
        }
        if (!collected.add(shellId)) {
            return;
        }
        if (shellMapper == null) {
            return;
        }
        Shell shell = shellMapper.selectById(shellId);
        if (shell == null || !StringUtils.hasLength(shell.getReference())) {
            return;
        }
        for (String ref : shell.getReference().split(",")) {
            if (StringUtils.hasLength(ref)) {
                try {
                    Long refId = Long.parseLong(ref.trim());
                    collectReferencedShellIds(refId, collected);
                } catch (NumberFormatException ignored) {
                    // 忽略格式异常的引用 ID
                }
            }
        }
    }

    private void saveStepMetrics(Long etlRunId, List<Map<String, Object>> stepInfos) {
        if (etlRunId == null || CollectionUtils.isEmpty(stepInfos)) {
            return;
        }
        for (Map<String, Object> stepInfo : stepInfos) {
            EtlRunStepMetric metric = new EtlRunStepMetric();
            metric.setEtlRunId(etlRunId);
            metric.setStepName(asString(stepInfo.get("stepName")));
            metric.setStepCopy(asString(stepInfo.get("stepCopy")));
            metric.setLinesRead(asLong(stepInfo.get("totalLinesRead")));
            metric.setLinesWritten(asLong(stepInfo.get("totalLinesWritten")));
            metric.setLinesInput(asLong(stepInfo.get("totalLinesInput")));
            metric.setLinesOutput(asLong(stepInfo.get("totalLinesOutput")));
            metric.setLinesUpdated(asLong(stepInfo.get("totalLinesUpdated")));
            metric.setLinesRejected(asLong(stepInfo.get("totalLinesRejected")));
            metric.setErrors(asLong(stepInfo.get("totalErrors")));
            metric.setDurationMs(durationMillis(stepInfo.get("second")));
            metric.setSpeed(asString(stepInfo.get("speed")));
            metric.setStatus(Constant.ACTIVE);
            metric.setVersion(1);
            etlRunStepMetricMapper.insert(metric);
        }
    }

    private String relationKey(Long shellId, String stepName) {
        return shellId + ":" + (stepName == null ? "" : stepName);
    }

    private String relationKey(Long shellId, String stepName, Long targetAssetId) {
        return relationKey(shellId, stepName) + ":" + targetAssetId;
    }

    private String relationKey(Long shellId, String stepName, Long sourceAssetId, Long targetAssetId) {
        return relationKey(shellId, stepName, targetAssetId) + ":" + sourceAssetId;
    }

    private Long asLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        String text = String.valueOf(value).replaceAll("[^0-9-]", "");
        if (!StringUtils.hasLength(text) || "-".equals(text)) {
            return 0L;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long durationMillis(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).replace(",", "").replaceAll("[^0-9.\\-]", "").trim();
        if (!StringUtils.hasLength(text) || "-".equals(text)) {
            return null;
        }
        try {
            return new BigDecimal(text).multiply(BigDecimal.valueOf(1000)).longValue();
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

}
