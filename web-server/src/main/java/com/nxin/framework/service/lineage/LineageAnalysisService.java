package com.nxin.framework.service.lineage;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.entity.lineage.LineageAnalysisLog;
import com.nxin.framework.entity.lineage.LineageAsset;
import com.nxin.framework.entity.lineage.LineageRelation;
import com.nxin.framework.entity.trace.LineageFieldMapping;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.kettle.ShellMapper;
import com.nxin.framework.mapper.lineage.LineageAnalysisLogMapper;
import com.nxin.framework.mapper.lineage.LineageAssetMapper;
import com.nxin.framework.mapper.lineage.LineageRelationMapper;
import com.nxin.framework.mapper.trace.LineageFieldMappingMapper;
import com.nxin.framework.service.kettle.KettleGeneratorService;
import com.nxin.framework.vo.PageVo;
import com.nxin.framework.vo.lineage.LineageAnalysisLogVo;
import com.nxin.framework.vo.lineage.LineageAssetVo;
import com.nxin.framework.vo.lineage.LineageGraphEdgeVo;
import com.nxin.framework.vo.lineage.LineageGraphNodeVo;
import com.nxin.framework.vo.lineage.LineageGraphVo;
import com.nxin.framework.vo.lineage.LineageRelationVo;
import org.pentaho.di.core.exception.KettleStepException;
import org.pentaho.di.job.JobMeta;
import org.pentaho.di.trans.TransMeta;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class LineageAnalysisService {
    @Autowired
    private ShellMapper shellMapper;
    @Autowired
    private KettleGeneratorService kettleGeneratorService;
    @Autowired
    private KettleLineageAnalyzer kettleLineageAnalyzer;
    @Autowired
    private LineageAssetMapper lineageAssetMapper;
    @Autowired
    private LineageRelationMapper lineageRelationMapper;
    @Autowired
    private LineageAnalysisLogMapper lineageAnalysisLogMapper;
    @Autowired
    private LineageFieldMappingMapper lineageFieldMappingMapper;

    @Transactional
    public LineageAnalysisResult refreshShell(Long shellId) {
        Shell shell = shellMapper.selectById(shellId);
        if (shell == null || !Constant.ACTIVE.equals(shell.getStatus())) {
            LineageAnalysisResult empty = new LineageAnalysisResult();
            writeLog(shellId, null, "FAILED", "Shell不存在或已删除", 0, 0, LocalDateTime.now());
            throw new IllegalStateException("Shell不存在或已删除");
        }
        LocalDateTime startedAt = LocalDateTime.now();
        try {
            LineageAnalysisResult result = analyzeShell(shell, shell.getId(), new HashSet<>());
            persist(result);
            writeLog(shell.getId(), shell.getProjectId(), "SUCCESS", "血缘分析完成", result.getRelations().size(), result.getFieldMappings().size(), startedAt);
            return result;
        } catch (Exception e) {
            writeLog(shell.getId(), shell.getProjectId(), "FAILED", e.getMessage(), 0, 0, startedAt);
            throw e;
        }
    }

    @Transactional
    public int rebuildProject(Long projectId) {
        LambdaQueryWrapper<Shell> query = new LambdaQueryWrapper<>();
        query.eq(Shell::getProjectId, projectId);
        query.eq(Shell::getStatus, Constant.ACTIVE);
        query.in(Shell::getCategory, Constant.JOB, Constant.TRANSFORM);
        List<Shell> shells = shellMapper.selectList(query);
        for (Shell shell : shells) {
            try {
                LocalDateTime startedAt = LocalDateTime.now();
                LineageAnalysisResult result = analyzeShell(shell, shell.getId(), new HashSet<>());
                persist(result);
                writeLog(shell.getId(), shell.getProjectId(), "SUCCESS", "血缘分析完成", result.getRelations().size(), result.getFieldMappings().size(), startedAt);
            } catch (Exception e) {
                writeLog(shell.getId(), shell.getProjectId(), "FAILED", e.getMessage(), 0, 0, LocalDateTime.now());
            }
        }
        return shells.size();
    }

    public PageVo<LineageAssetVo> pageAssets(Long projectId, String assetType, String keyword, int pageNo, int pageSize) {
        LambdaQueryWrapper<LineageAsset> query = new LambdaQueryWrapper<>();
        String normalizedKeyword = keyword == null ? null : keyword.trim();
        query.eq(LineageAsset::getStatus, Constant.ACTIVE);
        query.eq(projectId != null, LineageAsset::getProjectId, projectId);
        query.eq(StringUtils.hasLength(assetType), LineageAsset::getAssetType, assetType);
        if (StringUtils.hasLength(normalizedKeyword)) {
            query.and(wrapper -> wrapper.like(LineageAsset::getAssetName, normalizedKeyword)
                    .or()
                    .like(LineageAsset::getAssetKey, normalizedKeyword)
                    .or()
                    .like(LineageAsset::getAssetType, normalizedKeyword)
                    .or()
                    .like(LineageAsset::getDatasourceName, normalizedKeyword)
                    .or()
                    .like(LineageAsset::getSchemaName, normalizedKeyword)
                    .or()
                    .like(LineageAsset::getTableName, normalizedKeyword)
                    .or()
                    .like(LineageAsset::getLocation, normalizedKeyword));
        }
        query.orderByDesc(LineageAsset::getModifyTime).orderByDesc(LineageAsset::getId);
        Page<LineageAsset> page = lineageAssetMapper.selectPage(new Page<>(pageNo, pageSize), query);
        return new PageVo<>(page.getTotal(), page.getRecords().stream().map(this::toAssetVo).collect(Collectors.toList()));
    }

    public LineageAssetVo asset(Long assetId) {
        LineageAsset asset = lineageAssetMapper.selectById(assetId);
        return asset == null || !Constant.ACTIVE.equals(asset.getStatus()) ? null : toAssetVo(asset);
    }

    public LineageGraphVo shellGraph(Long shellId) {
        LambdaQueryWrapper<LineageRelation> query = new LambdaQueryWrapper<>();
        query.eq(LineageRelation::getStatus, Constant.ACTIVE);
        query.and(wrapper -> wrapper.eq(LineageRelation::getShellId, shellId).or().eq(LineageRelation::getRootShellId, shellId));
        return buildGraph(lineageRelationMapper.selectList(query));
    }

    public LineageGraphVo upstream(Long assetId, int depth) {
        return traverse(assetId, depth, true);
    }

    public LineageGraphVo downstream(Long assetId, int depth) {
        return traverse(assetId, depth, false);
    }

    public PageVo<LineageAnalysisLogVo> logs(Long projectId, Long shellId, int pageNo, int pageSize) {
        LambdaQueryWrapper<LineageAnalysisLog> query = new LambdaQueryWrapper<>();
        query.eq(projectId != null, LineageAnalysisLog::getProjectId, projectId);
        query.eq(shellId != null, LineageAnalysisLog::getShellId, shellId);
        query.orderByDesc(LineageAnalysisLog::getStartedAt).orderByDesc(LineageAnalysisLog::getId);
        Page<LineageAnalysisLog> page = lineageAnalysisLogMapper.selectPage(new Page<>(pageNo, pageSize), query);
        return new PageVo<>(page.getTotal(), page.getRecords().stream().map(this::toLogVo).collect(Collectors.toList()));
    }

    /**
     * 递归分析 Shell 的血缘关系（不做持久化和日志，由顶层调用方统一处理）
     */
    private LineageAnalysisResult analyzeShell(Shell shell, Long rootShellId, Set<Long> visiting) {
        if (!visiting.add(shell.getId())) {
            throw new IllegalStateException("检测到Job循环引用: " + shell.getName());
        }
        try {
            deactivateRelations(shell.getId(), rootShellId);
            if (Constant.TRANSFORM.equals(shell.getCategory())) {
                deactivateFieldMappings(shell.getId(), rootShellId);
                Shell runtimeShell = withContent(shell);
                Map<String, Object> meta = kettleGeneratorService.getTransMeta(runtimeShell, false);
                return kettleLineageAnalyzer.analyze(shell.getId(), shell.getProjectId(), rootShellId, (TransMeta) meta.get("transMeta"));
            } else if (Constant.JOB.equals(shell.getCategory())) {
                return analyzeJob(shell, rootShellId, visiting);
            } else {
                return new LineageAnalysisResult();
            }
        } catch (KettleStepException e) {
            throw new RuntimeException(e);
        } finally {
            visiting.remove(shell.getId());
        }
    }

    private LineageAnalysisResult analyzeJob(Shell shell, Long rootShellId, Set<Long> visiting) {
        Shell runtimeShell = withContent(shell);
        Map<String, Object> meta = kettleGeneratorService.getJobMeta(runtimeShell, false);
        JobMeta ignored = (JobMeta) meta.get("jobMeta");
        LineageAnalysisResult aggregate = new LineageAnalysisResult();
        if (!StringUtils.hasLength(shell.getReference())) {
            return aggregate;
        }
        for (String reference : shell.getReference().split(",")) {
            if (!StringUtils.hasLength(reference)) {
                continue;
            }
            Shell child = shellMapper.selectById(Long.parseLong(reference));
            if (child != null && Constant.ACTIVE.equals(child.getStatus())) {
                LineageAnalysisResult childResult = analyzeShell(child, rootShellId, visiting);
                aggregate.getAssets().addAll(childResult.getAssets());
                aggregate.getRelations().addAll(childResult.getRelations());
                aggregate.getFieldMappings().addAll(childResult.getFieldMappings());
            }
        }
        return aggregate;
    }

    private Shell withContent(Shell shell) {
        if (!StringUtils.hasLength(shell.getContent()) && StringUtils.hasLength(shell.getGraphXml())) {
            shell.setContent(shell.getGraphXml());
        }
        return shell;
    }

    private void persist(LineageAnalysisResult result) {
        Map<String, LineageAsset> assetMap = new HashMap<>();
        for (LineageAssetRef ref : result.getAssets()) {
            LineageAsset asset = upsertAsset(ref);
            assetMap.put(assetMapKey(ref.getProjectId(), ref.getAssetKey()), asset);
        }
        for (LineageRelationRef ref : result.getRelations()) {
            LineageAsset source = assetMap.get(assetMapKey(ref.getProjectId(), ref.getSourceAssetKey()));
            LineageAsset target = assetMap.get(assetMapKey(ref.getProjectId(), ref.getTargetAssetKey()));
            if (source == null || target == null) {
                continue;
            }
            LineageRelation relation = new LineageRelation();
            relation.setSourceAssetId(source.getId());
            relation.setTargetAssetId(target.getId());
            relation.setShellId(ref.getShellId());
            relation.setRootShellId(ref.getRootShellId());
            relation.setProjectId(ref.getProjectId());
            relation.setStepName(ref.getStepName());
            relation.setStepType(ref.getStepType());
            relation.setRelationType(ref.getRelationType());
            relation.setConfidence(ref.getConfidence());
            relation.setEvidence(ref.getEvidence());
            relation.setStatus(Constant.ACTIVE);
            relation.setVersion(1);
            lineageRelationMapper.insert(relation);
        }
        persistFieldMappings(result, assetMap);
    }

    private void persistFieldMappings(LineageAnalysisResult result, Map<String, LineageAsset> assetMap) {
        if (lineageFieldMappingMapper == null) {
            return;
        }
        if (CollectionUtils.isEmpty(result.getFieldMappings())) {
            return;
        }
        for (LineageFieldMappingRef ref : result.getFieldMappings()) {
            List<LineageRelationRef> relationRefs = relationsByStep(result, ref.getShellId(), ref.getStepName());
            String sourceAssetKey = StringUtils.hasLength(ref.getSourceAssetKey())
                    ? ref.getSourceAssetKey()
                    : uniqueSourceAssetKey(relationRefs);
            String targetAssetKey = StringUtils.hasLength(ref.getTargetAssetKey())
                    ? ref.getTargetAssetKey()
                    : uniqueTargetAssetKey(relationRefs);
            LineageAsset target = assetMap.get(assetMapKey(ref.getProjectId(), targetAssetKey));
            if (target == null || !StringUtils.hasLength(ref.getTargetField())) {
                continue;
            }
            LineageAsset source = assetMap.get(assetMapKey(ref.getProjectId(), sourceAssetKey));
            LineageFieldMapping mapping = new LineageFieldMapping();
            mapping.setProjectId(ref.getProjectId());
            mapping.setShellId(ref.getShellId());
            mapping.setRootShellId(ref.getRootShellId());
            mapping.setSourceAssetId(source == null ? null : source.getId());
            mapping.setSourceField(ref.getSourceField());
            mapping.setTargetAssetId(target.getId());
            mapping.setTargetField(ref.getTargetField());
            mapping.setStepName(ref.getStepName());
            mapping.setStepType(ref.getStepType());
            mapping.setMappingType(ref.getMappingType());
            mapping.setExpression(ref.getExpression());
            mapping.setConfidence(ref.getConfidence());
            mapping.setEvidence(ref.getEvidence());
            mapping.setStatusFlag(Constant.ACTIVE);
            mapping.setVersion(1);
            lineageFieldMappingMapper.insert(mapping);
        }
    }

    private List<LineageRelationRef> relationsByStep(LineageAnalysisResult result, Long shellId, String stepName) {
        if (shellId == null || !StringUtils.hasLength(stepName)) {
            return List.of();
        }
        return result.getRelations().stream()
                .filter(relation -> shellId.equals(relation.getShellId()) && stepName.equals(relation.getStepName()))
                .collect(Collectors.toList());
    }

    private String uniqueSourceAssetKey(List<LineageRelationRef> relations) {
        return uniqueAssetKey(relations.stream().map(LineageRelationRef::getSourceAssetKey).collect(Collectors.toSet()));
    }

    private String uniqueTargetAssetKey(List<LineageRelationRef> relations) {
        return uniqueAssetKey(relations.stream().map(LineageRelationRef::getTargetAssetKey).collect(Collectors.toSet()));
    }

    private String uniqueAssetKey(Set<String> assetKeys) {
        assetKeys.remove(null);
        return assetKeys.size() == 1 ? assetKeys.iterator().next() : null;
    }

    private LineageAsset upsertAsset(LineageAssetRef ref) {
        LambdaQueryWrapper<LineageAsset> query = new LambdaQueryWrapper<>();
        query.eq(LineageAsset::getProjectId, ref.getProjectId());
        query.eq(LineageAsset::getAssetType, ref.getAssetType());
        query.eq(LineageAsset::getAssetKey, ref.getAssetKey());
        LineageAsset asset = lineageAssetMapper.selectOne(query);
        if (asset == null) {
            asset = new LineageAsset();
            asset.setAssetType(ref.getAssetType());
            asset.setAssetKey(ref.getAssetKey());
            asset.setVersion(1);
        }
        asset.setAssetName(ref.getAssetName());
        asset.setDatasourceId(ref.getDatasourceId());
        asset.setDatasourceName(ref.getDatasourceName());
        asset.setSchemaName(ref.getSchemaName());
        asset.setTableName(ref.getTableName());
        asset.setLocation(ref.getLocation());
        asset.setProjectId(ref.getProjectId());
        asset.setStatus(Constant.ACTIVE);
        if (asset.getId() == null) {
            lineageAssetMapper.insert(asset);
        } else {
            lineageAssetMapper.updateById(asset);
        }
        return asset;
    }

    private String assetMapKey(Long projectId, String assetKey) {
        return projectId + ":" + assetKey;
    }

    /**
     * 仅停用指定 Shell 自身的血缘关系（不影响同一 Job 下其他子 Shell 的关系）
     */
    private void deactivateRelations(Long shellId, Long rootShellId) {
        UpdateWrapper<LineageRelation> update = new UpdateWrapper<>();
        update.eq("shell_id", shellId);
        update.eq("root_shell_id", rootShellId);
        update.eq("status", Constant.ACTIVE);
        update.set("status", Constant.INACTIVE);
        lineageRelationMapper.update(update);
    }

    private void deactivateFieldMappings(Long shellId, Long rootShellId) {
        if (lineageFieldMappingMapper == null) {
            return;
        }
        UpdateWrapper<LineageFieldMapping> update = new UpdateWrapper<>();
        update.eq("shell_id", shellId);
        update.eq("root_shell_id", rootShellId);
        update.eq("status_flag", Constant.ACTIVE);
        update.set("status_flag", Constant.INACTIVE);
        lineageFieldMappingMapper.update(update);
    }

    private void writeLog(Long shellId, Long projectId, String status, String message, int relationCount, int columnMappingCount, LocalDateTime startedAt) {
        LineageAnalysisLog log = new LineageAnalysisLog();
        log.setShellId(shellId);
        log.setProjectId(projectId);
        log.setStatus(status);
        log.setMessage(message);
        log.setRelationCount(relationCount);
        log.setColumnMappingCount(columnMappingCount);
        log.setStartedAt(startedAt);
        log.setFinishedAt(LocalDateTime.now());
        log.setVersion(1);
        lineageAnalysisLogMapper.insert(log);
    }

    private LineageGraphVo traverse(Long assetId, int depth, boolean upstream) {
        LineageAsset root = lineageAssetMapper.selectById(assetId);
        if (root == null || root.getProjectId() == null || !Constant.ACTIVE.equals(root.getStatus())) {
            return new LineageGraphVo();
        }
        int maxDepth = Math.max(1, Math.min(depth, 6));
        List<LineageRelation> collected = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        Queue<Long> queue = new ArrayDeque<>();
        Queue<Integer> levels = new ArrayDeque<>();
        queue.add(assetId);
        levels.add(0);
        visited.add(assetId);
        while (!queue.isEmpty()) {
            Long current = queue.poll();
            Integer level = levels.poll();
            if (level >= maxDepth) {
                continue;
            }
            LambdaQueryWrapper<LineageRelation> query = new LambdaQueryWrapper<>();
            query.eq(LineageRelation::getStatus, Constant.ACTIVE);
            query.eq(LineageRelation::getProjectId, root.getProjectId());
            if (upstream) {
                query.eq(LineageRelation::getTargetAssetId, current);
            } else {
                query.eq(LineageRelation::getSourceAssetId, current);
            }
            List<LineageRelation> relations = lineageRelationMapper.selectList(query);
            collected.addAll(relations);
            for (LineageRelation relation : relations) {
                Long next = upstream ? relation.getSourceAssetId() : relation.getTargetAssetId();
                if (visited.add(next)) {
                    queue.add(next);
                    levels.add(level + 1);
                }
            }
        }
        return buildGraph(collected);
    }

    private LineageGraphVo buildGraph(List<LineageRelation> relations) {
        LineageGraphVo graph = new LineageGraphVo();
        Set<Long> assetIds = new HashSet<>();
        for (LineageRelation relation : relations) {
            assetIds.add(relation.getSourceAssetId());
            assetIds.add(relation.getTargetAssetId());
        }
        Map<Long, LineageAsset> assets = assetIds.isEmpty()
                ? new HashMap<>()
                : lineageAssetMapper.selectBatchIds(assetIds).stream().collect(Collectors.toMap(LineageAsset::getId, asset -> asset));
        Map<Long, LineageGraphNodeVo> nodes = new LinkedHashMap<>();
        for (LineageRelation relation : relations) {
            addNode(nodes, assets.get(relation.getSourceAssetId()));
            addNode(nodes, assets.get(relation.getTargetAssetId()));
            LineageGraphEdgeVo edge = new LineageGraphEdgeVo();
            edge.setSource(String.valueOf(relation.getSourceAssetId()));
            edge.setTarget(String.valueOf(relation.getTargetAssetId()));
            edge.setLabel(relation.getRelationType());
            graph.getEdges().add(edge);
            graph.getRelations().add(toRelationVo(relation, assets));
        }
        graph.setNodes(new ArrayList<>(nodes.values()));
        return graph;
    }

    private void addNode(Map<Long, LineageGraphNodeVo> nodes, LineageAsset asset) {
        if (asset == null || nodes.containsKey(asset.getId())) {
            return;
        }
        LineageGraphNodeVo node = new LineageGraphNodeVo();
        node.setId(String.valueOf(asset.getId()));
        node.setName(asset.getAssetName());
        node.setType(asset.getAssetType());
        nodes.put(asset.getId(), node);
    }

    private LineageAssetVo toAssetVo(LineageAsset asset) {
        LineageAssetVo vo = new LineageAssetVo();
        vo.setId(asset.getId());
        vo.setAssetType(asset.getAssetType());
        vo.setAssetKey(asset.getAssetKey());
        vo.setAssetName(asset.getAssetName());
        vo.setDatasourceName(asset.getDatasourceName());
        vo.setLocation(asset.getLocation());
        return vo;
    }

    private LineageRelationVo toRelationVo(LineageRelation relation, Map<Long, LineageAsset> assets) {
        LineageRelationVo vo = new LineageRelationVo();
        vo.setId(relation.getId());
        vo.setSourceAssetId(relation.getSourceAssetId());
        vo.setTargetAssetId(relation.getTargetAssetId());
        vo.setShellId(relation.getShellId());
        vo.setRootShellId(relation.getRootShellId());
        LineageAsset source = assets.get(relation.getSourceAssetId());
        LineageAsset target = assets.get(relation.getTargetAssetId());
        vo.setSourceAssetName(source == null ? null : source.getAssetName());
        vo.setTargetAssetName(target == null ? null : target.getAssetName());
        vo.setStepName(relation.getStepName());
        vo.setStepType(relation.getStepType());
        vo.setRelationType(relation.getRelationType());
        vo.setConfidence(relation.getConfidence());
        return vo;
    }

    private LineageAnalysisLogVo toLogVo(LineageAnalysisLog log) {
        LineageAnalysisLogVo vo = new LineageAnalysisLogVo();
        vo.setId(log.getId());
        vo.setShellId(log.getShellId());
        vo.setProjectId(log.getProjectId());
        vo.setStatus(log.getStatus());
        vo.setMessage(log.getMessage());
        vo.setRelationCount(log.getRelationCount());
        vo.setColumnMappingCount(log.getColumnMappingCount());
        vo.setStartedAt(log.getStartedAt());
        vo.setFinishedAt(log.getFinishedAt());
        return vo;
    }
}
