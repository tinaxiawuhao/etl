package com.nxin.framework.service.kettle;

import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.entity.kettle.ShellPublish;
import com.nxin.framework.entity.kettle.ShellPublishStepFieldMetadata;
import com.nxin.framework.entity.kettle.ShellStepFieldMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.kettle.ShellMapper;
import com.nxin.framework.mapper.kettle.ShellPublishMapper;
import com.nxin.framework.mapper.kettle.ShellPublishStepFieldMetadataMapper;
import com.nxin.framework.mapper.kettle.ShellStepFieldMetadataMapper;
import com.nxin.framework.vo.kettle.StepFieldMetadataGroupVo;
import com.nxin.framework.vo.kettle.StepFieldMetadataVo;
import com.nxin.framework.vo.kettle.TransformStepFieldMetadataVo;
import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.core.row.ValueMetaInterface;
import org.pentaho.di.core.xml.XMLHandler;
import org.pentaho.di.trans.TransHopMeta;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.w3c.dom.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ShellStepFieldMetadataService {

    private final ShellStepFieldMetadataMapper shellMetadataMapper;
    private final ShellPublishStepFieldMetadataMapper publishMetadataMapper;
    private final ShellMapper shellMapper;
    private final ShellPublishMapper shellPublishMapper;

    public ShellStepFieldMetadataService(ShellStepFieldMetadataMapper shellMetadataMapper,
                                         ShellPublishStepFieldMetadataMapper publishMetadataMapper,
                                         ShellMapper shellMapper,
                                         ShellPublishMapper shellPublishMapper) {
        this.shellMetadataMapper = shellMetadataMapper;
        this.publishMetadataMapper = publishMetadataMapper;
        this.shellMapper = shellMapper;
        this.shellPublishMapper = shellPublishMapper;
    }

    public void refreshShellMetadata(Shell shell, TransMeta transMeta, Map<String, String> idNameMapping) {
        replaceShellRows(shell.getId(), extractShellRows(shell, transMeta, idNameMapping));
    }

    public void replaceShellRows(Long shellId, List<ShellStepFieldMetadata> rows) {
        shellMetadataMapper.deleteByShellId(shellId);
        for (ShellStepFieldMetadata row : rows) {
            shellMetadataMapper.insert(row);
        }
    }

    public void snapshotPublishMetadata(ShellPublish publish) {
        publishMetadataMapper.deleteByShellPublishId(publish.getId());
        Shell shell = shellMapper.selectById(publish.getShellId());
        if (shell == null || !Constant.TRANSFORM.equals(shell.getCategory())) {
            return;
        }
        for (ShellStepFieldMetadata source : extractPublishRows(shell, publish.getKettleXml())) {
            publishMetadataMapper.insert(copyToPublish(source, publish.getId()));
        }
    }

    public TransformStepFieldMetadataVo shellMetadata(Long shellId) {
        Shell shell = shellMapper.selectById(shellId);
        List<ShellStepFieldMetadata> rows = shellMetadataMapper.selectByShellId(shellId);
        return groupShellRows(shell, rows);
    }

    public TransformStepFieldMetadataVo publishMetadata(Long shellPublishId) {
        ShellPublish publish = shellPublishMapper.selectById(shellPublishId);
        List<ShellPublishStepFieldMetadata> rows = publishMetadataMapper.selectByShellPublishId(shellPublishId);
        return groupPublishRows(publish, rows);
    }

    public List<TransformStepFieldMetadataVo> aggregatePublishMetadata(Long shellPublishId) {
        ShellPublish selected = shellPublishMapper.selectById(shellPublishId);
        if (selected == null) {
            return List.of();
        }
        List<Long> publishIds = new ArrayList<>();
        publishIds.add(selected.getId());
        if (StringUtils.hasLength(selected.getReference())) {
            publishIds.addAll(Arrays.stream(selected.getReference().split(","))
                    .filter(StringUtils::hasLength)
                    .map(Long::parseLong)
                    .collect(Collectors.toList()));
        }
        List<ShellPublish> publishes = shellPublishMapper.selectBatchIds(publishIds);
        Map<Long, ShellPublish> publishById = publishes.stream()
                .collect(Collectors.toMap(ShellPublish::getId, Function.identity()));
        List<ShellPublishStepFieldMetadata> rows = publishMetadataMapper.selectByShellPublishIds(publishIds);
        Map<Long, List<ShellPublishStepFieldMetadata>> rowsByPublish = rows.stream()
                .collect(Collectors.groupingBy(ShellPublishStepFieldMetadata::getShellPublishId));
        List<TransformStepFieldMetadataVo> result = new ArrayList<>();
        boolean selectedIsAggregateJob = StringUtils.hasLength(selected.getReference());
        for (Long publishId : publishIds) {
            if (selectedIsAggregateJob && Objects.equals(selected.getId(), publishId)) {
                continue;
            }
            List<ShellPublishStepFieldMetadata> publishRows = rowsByPublish.getOrDefault(publishId, List.of());
            result.add(groupPublishRows(publishById.get(publishId), publishRows));
        }
        return result;
    }

    private List<ShellStepFieldMetadata> extractPublishRows(Shell shell, String kettleXml) {
        if (!StringUtils.hasLength(kettleXml)) {
            log.warn("发布缺少 Kettle XML, shellId={}", shell.getId());
            return Collections.emptyList();
        }
        try {
            Document document = XMLHandler.loadXMLString(kettleXml);
            TransMeta transMeta = new TransMeta(document.getDocumentElement(), null);
            return extractShellRows(shell, transMeta, stepNameMapping(transMeta));
        } catch (Exception error) {
            log.error("发布转换步骤元数据生成失败, shellId={}, error={}", shell.getId(), error.getMessage());
            return Collections.emptyList();
        }
    }

    private Map<String, String> stepNameMapping(TransMeta transMeta) {
        Map<String, String> mapping = new LinkedHashMap<>();
        for (StepMeta stepMeta : transMeta.getSteps()) {
            mapping.put(stepMeta.getName(), stepMeta.getName());
        }
        return mapping;
    }

    private TransformStepFieldMetadataVo groupShellRows(Shell shell, List<ShellStepFieldMetadata> rows) {
        TransformStepFieldMetadataVo vo = new TransformStepFieldMetadataVo();
        if (shell != null) {
            vo.setShellId(shell.getId());
            vo.setShellName(shell.getName());
        } else if (rows != null && !rows.isEmpty()) {
            vo.setShellId(rows.get(0).getShellId());
        }
        vo.setSteps(groupShellStepRows(rows == null ? List.of() : rows));
        return vo;
    }

    private TransformStepFieldMetadataVo groupPublishRows(ShellPublish publish, List<ShellPublishStepFieldMetadata> rows) {
        TransformStepFieldMetadataVo vo = new TransformStepFieldMetadataVo();
        if (publish != null) {
            vo.setShellId(publish.getShellId());
            vo.setShellPublishId(publish.getId());
            vo.setShellName(publish.getName());
        } else if (rows != null && !rows.isEmpty()) {
            vo.setShellId(rows.get(0).getShellId());
            vo.setShellPublishId(rows.get(0).getShellPublishId());
        }
        vo.setSteps(groupPublishStepRows(rows == null ? List.of() : rows));
        return vo;
    }

    private List<StepFieldMetadataGroupVo> groupShellStepRows(List<ShellStepFieldMetadata> rows) {
        Map<String, StepFieldMetadataGroupVo> groups = new LinkedHashMap<>();
        for (ShellStepFieldMetadata row : rows) {
            StepFieldMetadataGroupVo group = groups.computeIfAbsent(row.getStepId(), ignored -> group(row.getStepId(), row.getStepName(), row.getStepType()));
            applyShellRow(group, row);
        }
        return new ArrayList<>(groups.values());
    }

    private List<StepFieldMetadataGroupVo> groupPublishStepRows(List<ShellPublishStepFieldMetadata> rows) {
        Map<String, StepFieldMetadataGroupVo> groups = new LinkedHashMap<>();
        for (ShellPublishStepFieldMetadata row : rows) {
            StepFieldMetadataGroupVo group = groups.computeIfAbsent(row.getStepId(), ignored -> group(row.getStepId(), row.getStepName(), row.getStepType()));
            applyPublishRow(group, row);
        }
        return new ArrayList<>(groups.values());
    }

    private StepFieldMetadataGroupVo group(String stepId, String stepName, String stepType) {
        StepFieldMetadataGroupVo group = new StepFieldMetadataGroupVo();
        group.setStepId(stepId);
        group.setStepName(stepName);
        group.setStepType(stepType);
        return group;
    }

    private void applyShellRow(StepFieldMetadataGroupVo group, ShellStepFieldMetadata row) {
        if (ShellStepFieldMetadata.RECORD_STEP_ERROR.equals(row.getRecordKind())) {
            group.setErrorMessage(row.getErrorMessage());
            return;
        }
        addField(group, row.getFieldDirection(), field(row));
    }

    private void applyPublishRow(StepFieldMetadataGroupVo group, ShellPublishStepFieldMetadata row) {
        if (ShellPublishStepFieldMetadata.RECORD_STEP_ERROR.equals(row.getRecordKind())) {
            group.setErrorMessage(row.getErrorMessage());
            return;
        }
        addField(group, row.getFieldDirection(), field(row));
    }

    private void addField(StepFieldMetadataGroupVo group, String direction, StepFieldMetadataVo field) {
        if (Objects.equals(ShellStepFieldMetadata.DIRECTION_INPUT, direction)) {
            group.getInputFields().add(field);
        } else if (Objects.equals(ShellStepFieldMetadata.DIRECTION_OUTPUT, direction)) {
            group.getOutputFields().add(field);
        }
    }

    private StepFieldMetadataVo field(ShellStepFieldMetadata row) {
        StepFieldMetadataVo field = new StepFieldMetadataVo();
        field.setFieldName(row.getFieldName());
        field.setFieldType(row.getFieldType());
        field.setFieldLength(row.getFieldLength());
        field.setFieldPrecision(row.getFieldPrecision());
        field.setFieldOrigin(row.getFieldOrigin());
        field.setFieldComment(row.getFieldComment());
        field.setFieldOrder(row.getFieldOrder());
        return field;
    }

    private StepFieldMetadataVo field(ShellPublishStepFieldMetadata row) {
        StepFieldMetadataVo field = new StepFieldMetadataVo();
        field.setFieldName(row.getFieldName());
        field.setFieldType(row.getFieldType());
        field.setFieldLength(row.getFieldLength());
        field.setFieldPrecision(row.getFieldPrecision());
        field.setFieldOrigin(row.getFieldOrigin());
        field.setFieldComment(row.getFieldComment());
        field.setFieldOrder(row.getFieldOrder());
        return field;
    }

    private ShellPublishStepFieldMetadata copyToPublish(ShellStepFieldMetadata source, Long publishId) {
        ShellPublishStepFieldMetadata target = new ShellPublishStepFieldMetadata();
        target.setProjectId(source.getProjectId());
        target.setShellId(source.getShellId());
        target.setShellPublishId(publishId);
        target.setStepId(source.getStepId());
        target.setStepName(source.getStepName());
        target.setStepType(source.getStepType());
        target.setFieldDirection(source.getFieldDirection());
        target.setFieldName(source.getFieldName());
        target.setFieldType(source.getFieldType());
        target.setFieldLength(source.getFieldLength());
        target.setFieldPrecision(source.getFieldPrecision());
        target.setFieldOrigin(source.getFieldOrigin());
        target.setFieldComment(source.getFieldComment());
        target.setFieldOrder(source.getFieldOrder());
        target.setRecordKind(source.getRecordKind());
        target.setErrorMessage(source.getErrorMessage());
        target.setCreateTime(LocalDateTime.now());
        return target;
    }

    public static List<ShellStepFieldMetadata> extractShellRows(
            Shell shell,
            TransMeta transMeta,
            Map<String, String> idNameMapping) {
        List<ShellStepFieldMetadata> rows = new ArrayList<>();
        String circularHopError = findCircularHopError(transMeta);
        if (circularHopError != null) {
            for (Map.Entry<String, String> entry : idNameMapping.entrySet()) {
                StepMeta stepMeta = transMeta.findStep(entry.getValue());
                rows.add(errorRow(shell, entry.getKey(), entry.getValue(), typeId(stepMeta), circularHopError));
            }
            return rows;
        }
        for (Map.Entry<String, String> entry : idNameMapping.entrySet()) {
            StepMeta stepMeta = transMeta.findStep(entry.getValue());
            String stepType = typeId(stepMeta);
            try {
                RowMetaInterface inputFields = transMeta.getPrevStepFields(stepMeta);
                appendRows(rows, shell, entry.getKey(), entry.getValue(), stepType,
                        ShellStepFieldMetadata.DIRECTION_INPUT, inputFields);
                RowMetaInterface outputFields = transMeta.getStepFields(stepMeta);
                appendRows(rows, shell, entry.getKey(), entry.getValue(), stepType,
                        ShellStepFieldMetadata.DIRECTION_OUTPUT, outputFields);
            } catch (Exception error) {
                rows.add(errorRow(shell, entry.getKey(), entry.getValue(), stepType, error.getMessage()));
            }
        }
        return rows;
    }

    public static ShellStepFieldMetadata fieldRow(
            Shell shell,
            String stepId,
            String stepName,
            String stepType,
            String direction,
            ValueMetaInterface value,
            int order) {
        ShellStepFieldMetadata row = baseRow(shell, stepId, stepName, stepType);
        row.setFieldDirection(direction);
        row.setFieldName(value.getName());
        row.setFieldType(value.getTypeDesc());
        row.setFieldLength(nonNegative(value.getLength()));
        row.setFieldPrecision(nonNegative(value.getPrecision()));
        row.setFieldOrigin(blankToNull(value.getOrigin()));
        row.setFieldComment(blankToNull(value.getComments()));
        row.setFieldOrder(order);
        row.setRecordKind(ShellStepFieldMetadata.RECORD_FIELD);
        return row;
    }

    private static void appendRows(List<ShellStepFieldMetadata> rows,
                                   Shell shell,
                                   String stepId,
                                   String stepName,
                                   String stepType,
                                   String direction,
                                   RowMetaInterface rowMeta) {
        if (rowMeta == null) {
            return;
        }
        for (int index = 0; index < rowMeta.size(); index++) {
            rows.add(fieldRow(shell, stepId, stepName, stepType, direction, rowMeta.getValueMeta(index), index));
        }
    }

    private static ShellStepFieldMetadata errorRow(Shell shell,
                                                   String stepId,
                                                   String stepName,
                                                   String stepType,
                                                   String message) {
        ShellStepFieldMetadata row = baseRow(shell, stepId, stepName, stepType);
        row.setFieldDirection(ShellStepFieldMetadata.DIRECTION_OUTPUT);
        row.setFieldOrder(0);
        row.setRecordKind(ShellStepFieldMetadata.RECORD_STEP_ERROR);
        row.setErrorMessage(message);
        return row;
    }

    private static ShellStepFieldMetadata baseRow(Shell shell, String stepId, String stepName, String stepType) {
        ShellStepFieldMetadata row = new ShellStepFieldMetadata();
        row.setProjectId(shell.getProjectId());
        row.setShellId(shell.getId());
        row.setStepId(stepId);
        row.setStepName(stepName);
        row.setStepType(stepType);
        row.setCreateTime(LocalDateTime.now());
        return row;
    }

    private static Long nonNegative(int value) {
        return value >= 0 ? (long) value : null;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static String typeId(StepMeta stepMeta) {
        return stepMeta == null ? null : stepMeta.getTypeId();
    }

    private static String findCircularHopError(TransMeta transMeta) {
        Map<StepMeta, List<StepMeta>> outgoing = new IdentityHashMap<>();
        for (TransHopMeta hop : transMeta.getTransHops()) {
            if (!hop.isEnabled() || hop.getFromStep() == null || hop.getToStep() == null) {
                continue;
            }
            outgoing.computeIfAbsent(hop.getFromStep(), ignored -> new ArrayList<>()).add(hop.getToStep());
        }
        Map<StepMeta, Integer> states = new IdentityHashMap<>();
        List<StepMeta> path = new ArrayList<>();
        for (StepMeta step : transMeta.getSteps()) {
            String cycle = findCycle(step, outgoing, states, path);
            if (cycle != null) {
                return "转换中存在循环连线，无法推导字段：" + cycle;
            }
        }
        return null;
    }

    private static String findCycle(StepMeta step,
                                    Map<StepMeta, List<StepMeta>> outgoing,
                                    Map<StepMeta, Integer> states,
                                    List<StepMeta> path) {
        Integer state = states.get(step);
        if (state != null) {
            if (state == 1) {
                int cycleStart = path.indexOf(step);
                List<String> names = new ArrayList<>();
                for (int index = cycleStart; index < path.size(); index++) {
                    names.add(path.get(index).getName());
                }
                names.add(step.getName());
                return String.join(" → ", names);
            }
            return null;
        }
        states.put(step, 1);
        path.add(step);
        for (StepMeta next : outgoing.getOrDefault(step, List.of())) {
            String cycle = findCycle(next, outgoing, states, path);
            if (cycle != null) {
                return cycle;
            }
        }
        path.remove(path.size() - 1);
        states.put(step, 2);
        return null;
    }
}
