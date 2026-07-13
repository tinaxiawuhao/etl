package com.nxin.framework.service.trace;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nxin.framework.dto.trace.TraceRunQueryDto;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.entity.lineage.LineageAsset;
import com.nxin.framework.entity.task.EtlRun;
import com.nxin.framework.entity.task.EtlRunStepMetric;
import com.nxin.framework.entity.trace.LineageRun;
import com.nxin.framework.entity.trace.LineageRunFieldMapping;
import com.nxin.framework.entity.trace.LineageRunRelation;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.kettle.ShellMapper;
import com.nxin.framework.mapper.lineage.LineageAssetMapper;
import com.nxin.framework.mapper.task.EtlRunMapper;
import com.nxin.framework.mapper.task.EtlRunStepMetricMapper;
import com.nxin.framework.mapper.trace.LineageRunMapper;
import com.nxin.framework.mapper.trace.LineageRunFieldMappingMapper;
import com.nxin.framework.mapper.trace.LineageRunRelationMapper;
import com.nxin.framework.service.lineage.LineageFieldMappingType;
import com.nxin.framework.vo.PageVo;
import com.nxin.framework.vo.trace.TraceAssetTraceVo;
import com.nxin.framework.vo.trace.TraceAssetVo;
import com.nxin.framework.vo.trace.TraceRunDetailVo;
import com.nxin.framework.vo.trace.TraceRunFieldMappingVo;
import com.nxin.framework.vo.trace.TraceRunMetricVo;
import com.nxin.framework.vo.trace.TraceRunRelationVo;
import com.nxin.framework.vo.trace.TraceRunVo;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class LineageTraceService {
    @Autowired
    private LineageRunMapper lineageRunMapper;
    @Autowired
    private LineageRunRelationMapper lineageRunRelationMapper;
    @Autowired
    private EtlRunStepMetricMapper etlRunStepMetricMapper;
    @Autowired
    private LineageRunFieldMappingMapper lineageRunFieldMappingMapper;
    @Autowired
    private LineageAssetMapper lineageAssetMapper;
    @Autowired
    private ShellMapper shellMapper;
    @Autowired
    private EtlRunMapper etlRunMapper;

    public PageVo<TraceRunVo> pageRuns(TraceRunQueryDto dto) {
        TraceRunQueryDto queryDto = dto == null ? new TraceRunQueryDto() : dto;
        if (queryDto.getProjectId() == null) {
            throw new IllegalArgumentException("projectId is required");
        }
        LambdaQueryWrapper<LineageRun> query = buildRunQuery(queryDto);
        List<Long> runIds = matchedRunIds(queryDto);
        if (runIds != null) {
            if (runIds.isEmpty()) {
                return new PageVo<>(0, Collections.emptyList());
            }
            query.in(LineageRun::getId, runIds);
        }
        Set<Long> etlRunIds = matchedEtlRunIds(queryDto);
        if (etlRunIds != null) {
            if (etlRunIds.isEmpty()) {
                return new PageVo<>(0, Collections.emptyList());
            }
            query.in(LineageRun::getEtlRunId, etlRunIds);
        }
        query.orderByDesc(LineageRun::getCreateTime).orderByDesc(LineageRun::getId);
        Page<LineageRun> page = lineageRunMapper.selectPage(new Page<>(pageNo(queryDto), pageSize(queryDto)), query);
        return new PageVo<>(page.getTotal(), enrichRuns(page.getRecords()));
    }

    public TraceRunDetailVo detail(Long runId) {
        LineageRun run = lineageRunMapper.selectById(runId);
        if (run == null || !Constant.ACTIVE.equals(run.getStatusFlag())) {
            return null;
        }
        TraceRunDetailVo detail = new TraceRunDetailVo();
        detail.setRun(enrichRuns(Collections.singletonList(run)).get(0));
        List<LineageRunRelation> relations = relationsByRunIds(Collections.singletonList(runId));
        Map<Long, TraceAssetVo> assetMap = assetMap(relations);
        detail.setRelations(relations.stream().map(relation -> toRelationVo(relation, assetMap)).collect(Collectors.toList()));
        detail.setMetrics(metricsByEtlRunIds(run.getEtlRunId() == null
                ? Collections.emptyList()
                : Collections.singletonList(run.getEtlRunId())).stream().map(this::toMetricVo).collect(Collectors.toList()));
        return detail;
    }

    public List<TraceRunFieldMappingVo> runFields(Long runId) {
        if (runId == null) {
            return Collections.emptyList();
        }
        LineageRun run = lineageRunMapper.selectById(runId);
        if (run == null || !Constant.ACTIVE.equals(run.getStatusFlag())) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<LineageRunFieldMapping> query = new LambdaQueryWrapper<>();
        query.eq(LineageRunFieldMapping::getStatusFlag, Constant.ACTIVE);
        query.eq(LineageRunFieldMapping::getLineageRunId, runId);
        query.orderByAsc(LineageRunFieldMapping::getId);
        List<LineageRunFieldMapping> mappings = lineageRunFieldMappingMapper.selectList(query);
        Set<Long> assetIds = new HashSet<>();
        for (LineageRunFieldMapping mapping : mappings) {
            assetIds.add(mapping.getSourceAssetId());
            assetIds.add(mapping.getTargetAssetId());
        }
        Map<Long, TraceAssetVo> assets = assetMapByIds(assetIds);
        return mappings.stream().map(mapping -> toFieldMappingVo(mapping, assets)).collect(Collectors.toList());
    }

    public PageVo<TraceRunVo> assetRuns(Long assetId, TraceRunQueryDto dto) {
        TraceRunQueryDto queryDto = dto == null ? new TraceRunQueryDto() : dto;
        if (queryDto.getProjectId() == null) {
            queryDto.setProjectId(resolveAssetProjectId(assetId));
        }
        queryDto.setAssetId(assetId);
        return pageRuns(queryDto);
    }

    public TraceAssetTraceVo assetTrace(Long assetId, int depth, int pageNo, int pageSize) {
        TraceAssetTraceVo vo = new TraceAssetTraceVo();
        vo.setAssetId(assetId);
        Long projectId = resolveAssetProjectId(assetId);

        TraceRunQueryDto dto = new TraceRunQueryDto();
        dto.setProjectId(projectId);
        dto.setAssetId(assetId);
        dto.setPageNo(pageNo);
        dto.setPageSize(pageSize);
        vo.setRuns(pageRuns(dto));

        List<LineageRunRelation> relations = relationsByAssetId(assetId, projectId);
        Map<Long, TraceAssetVo> assets = assetMap(relations);
        vo.setUpstreamAssets(distinctAssets(relations.stream()
                .filter(relation -> assetId.equals(relation.getTargetAssetId()))
                .map(LineageRunRelation::getSourceAssetId)
                .collect(Collectors.toList()), assets));
        vo.setDownstreamAssets(distinctAssets(relations.stream()
                .filter(relation -> assetId.equals(relation.getSourceAssetId()))
                .map(LineageRunRelation::getTargetAssetId)
                .collect(Collectors.toList()), assets));
        return vo;
    }

    private LambdaQueryWrapper<LineageRun> buildRunQuery(TraceRunQueryDto dto) {
        LambdaQueryWrapper<LineageRun> query = new LambdaQueryWrapper<>();
        query.eq(LineageRun::getStatusFlag, Constant.ACTIVE);
        query.eq(dto.getProjectId() != null, LineageRun::getProjectId, dto.getProjectId());
        query.and(dto.getShellId() != null, wrapper -> wrapper.eq(LineageRun::getShellId, dto.getShellId())
                .or()
                .eq(LineageRun::getRootShellId, dto.getShellId()));
        return query;
    }

    private Set<Long> matchedEtlRunIds(TraceRunQueryDto dto) {
        if (!StringUtils.hasLength(dto.getStatus())
                && !StringUtils.hasLength(dto.getRunType())
                && dto.getStartedFrom() == null
                && dto.getStartedTo() == null) {
            return null;
        }
        LambdaQueryWrapper<EtlRun> query = new LambdaQueryWrapper<>();
        query.eq(dto.getProjectId() != null, EtlRun::getProjectId, dto.getProjectId());
        query.eq(dto.getShellId() != null, EtlRun::getShellId, dto.getShellId());
        query.eq(StringUtils.hasLength(dto.getStatus()), EtlRun::getStatus, trim(dto.getStatus()));
        query.eq(StringUtils.hasLength(dto.getRunType()), EtlRun::getRunType, trim(dto.getRunType()));
        query.ge(dto.getStartedFrom() != null, EtlRun::getStartTime, dto.getStartedFrom());
        query.le(dto.getStartedTo() != null, EtlRun::getStartTime, dto.getStartedTo());
        return etlRunMapper.selectList(query).stream().map(EtlRun::getId).collect(Collectors.toSet());
    }

    private List<Long> matchedRunIds(TraceRunQueryDto dto) {
        Set<Long> relationMatchedRunIds = null;
        if (dto.getAssetId() != null) {
            if (!assetBelongsToProject(dto.getAssetId(), dto.getProjectId())) {
                return Collections.emptyList();
            }
            relationMatchedRunIds = runIdsByAssetIds(Collections.singleton(dto.getAssetId()), dto.getProjectId());
        }
        String keyword = trim(dto.getKeyword());
        if (StringUtils.hasLength(keyword)) {
            Set<Long> keywordMatchedRunIds = new HashSet<>();
            keywordMatchedRunIds.addAll(runIdsByRunMessage(keyword, dto.getProjectId()));
            keywordMatchedRunIds.addAll(runIdsByStep(keyword, dto.getProjectId()));
            Set<Long> assetIds = assetIdsByKeyword(keyword, dto.getProjectId());
            if (!assetIds.isEmpty()) {
                keywordMatchedRunIds.addAll(runIdsByAssetIds(assetIds, dto.getProjectId()));
            }
            if (relationMatchedRunIds == null) {
                relationMatchedRunIds = keywordMatchedRunIds;
            } else {
                relationMatchedRunIds.retainAll(keywordMatchedRunIds);
            }
        }
        String fieldName = trim(dto.getFieldName());
        if (StringUtils.hasLength(fieldName)) {
            Set<Long> fieldMatchedRunIds = runIdsByFieldName(fieldName, dto.getProjectId());
            if (relationMatchedRunIds == null) {
                relationMatchedRunIds = fieldMatchedRunIds;
            } else {
                relationMatchedRunIds.retainAll(fieldMatchedRunIds);
            }
        }
        return relationMatchedRunIds == null ? null : new ArrayList<>(relationMatchedRunIds);
    }

    private Set<Long> runIdsByRunMessage(String keyword, Long projectId) {
        LambdaQueryWrapper<EtlRun> etlQuery = new LambdaQueryWrapper<>();
        etlQuery.eq(projectId != null, EtlRun::getProjectId, projectId);
        etlQuery.like(EtlRun::getErrorMessage, keyword);
        Set<Long> etlRunIds = etlRunMapper.selectList(etlQuery).stream().map(EtlRun::getId).collect(Collectors.toSet());
        if (etlRunIds.isEmpty()) {
            return Collections.emptySet();
        }
        LambdaQueryWrapper<LineageRun> query = new LambdaQueryWrapper<>();
        query.eq(LineageRun::getStatusFlag, Constant.ACTIVE);
        query.eq(projectId != null, LineageRun::getProjectId, projectId);
        query.in(LineageRun::getEtlRunId, etlRunIds);
        return lineageRunMapper.selectList(query).stream().map(LineageRun::getId).collect(Collectors.toSet());
    }

    private Set<Long> runIdsByStep(String keyword, Long projectId) {
        LambdaQueryWrapper<LineageRunRelation> query = new LambdaQueryWrapper<>();
        query.eq(LineageRunRelation::getStatusFlag, Constant.ACTIVE);
        query.eq(projectId != null, LineageRunRelation::getProjectId, projectId);
        query.and(wrapper -> wrapper.like(LineageRunRelation::getStepName, keyword)
                .or()
                .like(LineageRunRelation::getStepType, keyword)
                .or()
                .like(LineageRunRelation::getEvidence, keyword));
        Set<Long> runIds = lineageRunRelationMapper.selectList(query).stream().map(LineageRunRelation::getLineageRunId).collect(Collectors.toSet());
        runIds.addAll(runIdsByFieldStep(keyword, projectId));
        return runIds;
    }

    private Set<Long> runIdsByFieldStep(String keyword, Long projectId) {
        LambdaQueryWrapper<LineageRunFieldMapping> query = new LambdaQueryWrapper<>();
        query.eq(LineageRunFieldMapping::getStatusFlag, Constant.ACTIVE);
        query.eq(projectId != null, LineageRunFieldMapping::getProjectId, projectId);
        query.and(wrapper -> wrapper.like(LineageRunFieldMapping::getStepName, keyword)
                .or()
                .like(LineageRunFieldMapping::getStepType, keyword)
                .or()
                .like(LineageRunFieldMapping::getEvidence, keyword));
        return lineageRunFieldMappingMapper.selectList(query).stream().map(LineageRunFieldMapping::getLineageRunId).collect(Collectors.toSet());
    }

    private Set<Long> runIdsByFieldName(String fieldName, Long projectId) {
        LambdaQueryWrapper<LineageRunFieldMapping> query = new LambdaQueryWrapper<>();
        query.eq(LineageRunFieldMapping::getStatusFlag, Constant.ACTIVE);
        query.eq(projectId != null, LineageRunFieldMapping::getProjectId, projectId);
        query.and(wrapper -> wrapper.like(LineageRunFieldMapping::getSourceField, fieldName)
                .or()
                .like(LineageRunFieldMapping::getTargetField, fieldName));
        return lineageRunFieldMappingMapper.selectList(query).stream().map(LineageRunFieldMapping::getLineageRunId).collect(Collectors.toSet());
    }

    private Set<Long> assetIdsByKeyword(String keyword, Long projectId) {
        LambdaQueryWrapper<LineageAsset> query = new LambdaQueryWrapper<>();
        query.eq(LineageAsset::getStatus, Constant.ACTIVE);
        query.eq(projectId != null, LineageAsset::getProjectId, projectId);
        query.and(wrapper -> wrapper.like(LineageAsset::getAssetName, keyword)
                .or()
                .like(LineageAsset::getAssetKey, keyword)
                .or()
                .like(LineageAsset::getAssetType, keyword)
                .or()
                .like(LineageAsset::getDatasourceName, keyword)
                .or()
                .like(LineageAsset::getSchemaName, keyword)
                .or()
                .like(LineageAsset::getTableName, keyword)
                .or()
                .like(LineageAsset::getLocation, keyword));
        return lineageAssetMapper.selectList(query).stream().map(LineageAsset::getId).collect(Collectors.toSet());
    }

    private Set<Long> runIdsByAssetIds(Set<Long> assetIds, Long projectId) {
        if (CollectionUtils.isEmpty(assetIds)) {
            return Collections.emptySet();
        }
        LambdaQueryWrapper<LineageRunRelation> query = new LambdaQueryWrapper<>();
        query.eq(LineageRunRelation::getStatusFlag, Constant.ACTIVE);
        query.eq(projectId != null, LineageRunRelation::getProjectId, projectId);
        query.and(wrapper -> wrapper.in(LineageRunRelation::getSourceAssetId, assetIds)
                .or()
                .in(LineageRunRelation::getTargetAssetId, assetIds));
        return lineageRunRelationMapper.selectList(query).stream().map(LineageRunRelation::getLineageRunId).collect(Collectors.toSet());
    }

    private boolean assetBelongsToProject(Long assetId, Long projectId) {
        if (assetId == null || projectId == null) {
            return true;
        }
        LineageAsset asset = lineageAssetMapper.selectById(assetId);
        return asset != null && projectId.equals(asset.getProjectId()) && Constant.ACTIVE.equals(asset.getStatus());
    }

    private List<TraceRunVo> enrichRuns(List<LineageRun> runs) {
        if (CollectionUtils.isEmpty(runs)) {
            return Collections.emptyList();
        }
        List<Long> runIds = runs.stream().map(LineageRun::getId).collect(Collectors.toList());
        Map<Long, List<LineageRunRelation>> relationMap = relationsByRunIds(runIds).stream()
                .collect(Collectors.groupingBy(LineageRunRelation::getLineageRunId));
        List<Long> etlRunIds = runs.stream().map(LineageRun::getEtlRunId).filter(id -> id != null).collect(Collectors.toList());
        Map<Long, List<EtlRunStepMetric>> metricMap = metricsByEtlRunIds(etlRunIds).stream()
                .collect(Collectors.groupingBy(EtlRunStepMetric::getEtlRunId));
        Map<Long, String> shellNameMap = shellNameMap(runs);
        Map<Long, EtlRun> etlRunMap = etlRunMap(runs);
        Map<Long, TraceAssetVo> assetMap = assetMap(relationMap.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toList()));
        return runs.stream().map(run -> toRunVo(run, relationMap.get(run.getId()), metricMap.get(run.getEtlRunId()), shellNameMap, etlRunMap, assetMap)).collect(Collectors.toList());
    }

    private List<LineageRunRelation> relationsByRunIds(List<Long> runIds) {
        if (CollectionUtils.isEmpty(runIds)) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<LineageRunRelation> query = new LambdaQueryWrapper<>();
        query.eq(LineageRunRelation::getStatusFlag, Constant.ACTIVE);
        query.in(LineageRunRelation::getLineageRunId, runIds);
        query.orderByAsc(LineageRunRelation::getId);
        return lineageRunRelationMapper.selectList(query);
    }

    private List<EtlRunStepMetric> metricsByEtlRunIds(List<Long> etlRunIds) {
        if (CollectionUtils.isEmpty(etlRunIds)) {
            return Collections.emptyList();
        }
        List<Long> ids = etlRunIds.stream().filter(id -> id != null).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<EtlRunStepMetric> query = new LambdaQueryWrapper<>();
        query.eq(EtlRunStepMetric::getStatus, Constant.ACTIVE);
        query.in(EtlRunStepMetric::getEtlRunId, ids);
        query.orderByAsc(EtlRunStepMetric::getId);
        return etlRunStepMetricMapper.selectList(query);
    }

    private List<LineageRunRelation> relationsByAssetId(Long assetId, Long projectId) {
        if (assetId == null) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<LineageRunRelation> query = new LambdaQueryWrapper<>();
        query.eq(LineageRunRelation::getStatusFlag, Constant.ACTIVE);
        query.eq(projectId != null, LineageRunRelation::getProjectId, projectId);
        query.and(wrapper -> wrapper.eq(LineageRunRelation::getSourceAssetId, assetId)
                .or()
                .eq(LineageRunRelation::getTargetAssetId, assetId));
        query.orderByDesc(LineageRunRelation::getId);
        return lineageRunRelationMapper.selectList(query);
    }

    private Map<Long, TraceAssetVo> assetMap(List<LineageRunRelation> relations) {
        Set<Long> assetIds = new HashSet<>();
        for (LineageRunRelation relation : relations) {
            assetIds.add(relation.getSourceAssetId());
            assetIds.add(relation.getTargetAssetId());
        }
        assetIds.remove(null);
        if (assetIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return lineageAssetMapper.selectBatchIds(assetIds).stream().collect(Collectors.toMap(LineageAsset::getId, this::toAssetVo));
    }

    private Map<Long, TraceAssetVo> assetMapByIds(Set<Long> assetIds) {
        if (CollectionUtils.isEmpty(assetIds)) {
            return Collections.emptyMap();
        }
        assetIds.remove(null);
        if (assetIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return lineageAssetMapper.selectBatchIds(assetIds).stream().collect(Collectors.toMap(LineageAsset::getId, this::toAssetVo));
    }

    private Map<Long, String> shellNameMap(List<LineageRun> runs) {
        Set<Long> shellIds = runs.stream().map(LineageRun::getShellId).filter(id -> id != null).collect(Collectors.toSet());
        if (shellIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> names = new HashMap<>();
        for (Shell shell : shellMapper.selectBatchIds(shellIds)) {
            if (shell.getId() != null && StringUtils.hasLength(shell.getName())) {
                names.put(shell.getId(), shell.getName());
            }
        }
        return names;
    }

    private Map<Long, EtlRun> etlRunMap(List<LineageRun> runs) {
        Set<Long> etlRunIds = runs.stream().map(LineageRun::getEtlRunId).filter(id -> id != null).collect(Collectors.toSet());
        if (etlRunIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<EtlRun> etlRuns = etlRunMapper.selectBatchIds(etlRunIds);
        if (CollectionUtils.isEmpty(etlRuns)) {
            return Collections.emptyMap();
        }
        return etlRuns.stream().collect(Collectors.toMap(EtlRun::getId, item -> item));
    }

    private TraceRunVo toRunVo(LineageRun run,
                               List<LineageRunRelation> relations,
                               List<EtlRunStepMetric> metrics,
                               Map<Long, String> shellNameMap,
                               Map<Long, EtlRun> etlRunMap,
                               Map<Long, TraceAssetVo> assetMap) {
        TraceRunVo vo = new TraceRunVo();
        BeanUtils.copyProperties(run, vo);
        vo.setShellName(shellNameMap.get(run.getShellId()));
        EtlRun etlRun = etlRunMap.get(run.getEtlRunId());
        if (etlRun != null) {
            vo.setRunType(etlRun.getRunType());
            vo.setStatus(etlRun.getStatus());
            vo.setStartedAt(etlRun.getStartTime());
            vo.setFinishedAt(etlRun.getEndTime());
            vo.setDurationMs(durationMs(etlRun.getStartTime(), etlRun.getEndTime()));
            vo.setMessage(etlRun.getErrorMessage());
            vo.setInstanceId(etlRun.getInstanceId());
        }
        List<LineageRunRelation> relationList = relations == null ? Collections.emptyList() : relations;
        List<EtlRunStepMetric> metricList = metrics == null ? Collections.emptyList() : metrics;
        vo.setRelationCount(relationList.size());
        vo.setMetricCount(metricList.size());
        vo.setTotalLinesRead(metricList.stream().map(EtlRunStepMetric::getLinesRead).filter(value -> value != null).reduce(0L, Long::sum));
        vo.setTotalLinesWritten(metricList.stream().map(EtlRunStepMetric::getLinesWritten).filter(value -> value != null).reduce(0L, Long::sum));
        vo.setTotalLinesInput(metricList.stream().map(EtlRunStepMetric::getLinesInput).filter(value -> value != null).reduce(0L, Long::sum));
        vo.setTotalLinesUpdated(metricList.stream().map(EtlRunStepMetric::getLinesUpdated).filter(value -> value != null).reduce(0L, Long::sum));
        vo.setTotalLinesOutput(metricList.stream().map(EtlRunStepMetric::getLinesOutput).filter(value -> value != null).reduce(0L, Long::sum));
        vo.setTotalLinesRejected(metricList.stream().map(EtlRunStepMetric::getLinesRejected).filter(value -> value != null).reduce(0L, Long::sum));
        vo.setTotalErrors(metricList.stream().map(EtlRunStepMetric::getErrors).filter(value -> value != null).reduce(0L, Long::sum));
        vo.setSourceAssets(distinctAssets(relationList.stream().map(LineageRunRelation::getSourceAssetId).collect(Collectors.toList()), assetMap));
        vo.setTargetAssets(distinctAssets(relationList.stream().map(LineageRunRelation::getTargetAssetId).collect(Collectors.toList()), assetMap));
        return vo;
    }

    private List<TraceAssetVo> distinctAssets(List<Long> assetIds, Map<Long, TraceAssetVo> assetMap) {
        if (CollectionUtils.isEmpty(assetIds) || CollectionUtils.isEmpty(assetMap)) {
            return Collections.emptyList();
        }
        List<TraceAssetVo> assets = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (Long assetId : assetIds) {
            if (assetId != null && seen.add(assetId) && assetMap.containsKey(assetId)) {
                assets.add(assetMap.get(assetId));
            }
        }
        return assets;
    }

    private TraceRunRelationVo toRelationVo(LineageRunRelation relation, Map<Long, TraceAssetVo> assetMap) {
        TraceRunRelationVo vo = new TraceRunRelationVo();
        BeanUtils.copyProperties(relation, vo);
        vo.setSourceAsset(assetMap.get(relation.getSourceAssetId()));
        vo.setTargetAsset(assetMap.get(relation.getTargetAssetId()));
        return vo;
    }

    private TraceRunMetricVo toMetricVo(EtlRunStepMetric metric) {
        TraceRunMetricVo vo = new TraceRunMetricVo();
        BeanUtils.copyProperties(metric, vo);
        return vo;
    }

    private TraceRunFieldMappingVo toFieldMappingVo(LineageRunFieldMapping mapping, Map<Long, TraceAssetVo> assetMap) {
        TraceRunFieldMappingVo vo = new TraceRunFieldMappingVo();
        BeanUtils.copyProperties(mapping, vo);
        vo.setMappingTypeLabel(LineageFieldMappingType.labelOf(mapping.getMappingType()));
        vo.setSourceAsset(assetMap.get(mapping.getSourceAssetId()));
        vo.setTargetAsset(assetMap.get(mapping.getTargetAssetId()));
        return vo;
    }

    private TraceAssetVo toAssetVo(LineageAsset asset) {
        TraceAssetVo vo = new TraceAssetVo();
        BeanUtils.copyProperties(asset, vo);
        return vo;
    }

    private Long resolveAssetProjectId(Long assetId) {
        LineageAsset asset = lineageAssetMapper.selectById(assetId);
        if (asset == null || asset.getProjectId() == null || !Constant.ACTIVE.equals(asset.getStatus())) {
            throw new IllegalArgumentException("asset project not found");
        }
        return asset.getProjectId();
    }

    private int pageNo(TraceRunQueryDto dto) {
        return dto.getPageNo() <= 0 ? 1 : dto.getPageNo();
    }

    private int pageSize(TraceRunQueryDto dto) {
        if (dto.getPageSize() <= 0) {
            return 10;
        }
        return Math.min(dto.getPageSize(), 100);
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private Long durationMs(java.time.LocalDateTime startedAt, java.time.LocalDateTime finishedAt) {
        if (startedAt == null || finishedAt == null) {
            return null;
        }
        return java.time.Duration.between(startedAt, finishedAt).toMillis();
    }
}
