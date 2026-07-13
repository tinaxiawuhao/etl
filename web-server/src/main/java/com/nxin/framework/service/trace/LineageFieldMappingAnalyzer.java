package com.nxin.framework.service.trace;

import com.nxin.framework.service.lineage.LineageConfidence;
import com.nxin.framework.service.lineage.LineageFieldMappingRef;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.StepMetaInterface;
import org.pentaho.di.trans.steps.calculator.CalculatorMeta;
import org.pentaho.di.trans.steps.calculator.CalculatorMetaFunction;
import org.pentaho.di.trans.steps.constant.ConstantMeta;
import org.pentaho.di.trans.steps.groupby.GroupByMeta;
import org.pentaho.di.trans.steps.insertupdate.InsertUpdateMeta;
import org.pentaho.di.trans.steps.scriptvalues_mod.ScriptValuesMetaMod;
import org.pentaho.di.trans.steps.synchronizeaftermerge.SynchronizeAfterMergeMeta;
import org.pentaho.di.trans.steps.tableoutput.TableOutputMeta;
import org.pentaho.di.trans.steps.update.UpdateMeta;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class LineageFieldMappingAnalyzer {
    private static class DerivedField {
        private final String mappingType;
        private final String expression;
        private final String evidence;

        private DerivedField(String mappingType, String expression, String evidence) {
            this.mappingType = mappingType;
            this.expression = expression;
            this.evidence = evidence;
        }
    }

    public List<LineageFieldMappingRef> analyze(Long shellId, Long projectId, Long rootShellId, TransMeta transMeta) {
        if (transMeta == null) {
            return List.of();
        }
        List<LineageFieldMappingRef> mappings = new ArrayList<>();
        for (StepMeta stepMeta : transMeta.getSteps()) {
            StepMetaInterface step = stepMeta.getStepMetaInterface();
            if (step instanceof TableOutputMeta meta) {
                addDirectMappings(mappings, shellId, projectId, rootShellId, stepMeta,
                        meta.getFieldStream(), meta.getFieldDatabase(), null, derivedFieldsByName(transMeta, stepMeta));
            } else if (step instanceof UpdateMeta meta) {
                addDirectMappings(mappings, shellId, projectId, rootShellId, stepMeta,
                        meta.getUpdateStream(), meta.getUpdateLookup(), null, derivedFieldsByName(transMeta, stepMeta));
            } else if (step instanceof InsertUpdateMeta meta) {
                addDirectMappings(mappings, shellId, projectId, rootShellId, stepMeta,
                        meta.getUpdateStream(), meta.getUpdateLookup(), meta.getUpdate(), derivedFieldsByName(transMeta, stepMeta));
            } else if (step instanceof SynchronizeAfterMergeMeta meta) {
                addDirectMappings(mappings, shellId, projectId, rootShellId, stepMeta,
                        meta.getUpdateStream(), meta.getUpdateLookup(), meta.getUpdate(), derivedFieldsByName(transMeta, stepMeta));
            }
        }
        return mappings;
    }

    private void addDirectMappings(List<LineageFieldMappingRef> mappings,
                                   Long shellId,
                                   Long projectId,
                                   Long rootShellId,
                                   StepMeta stepMeta,
                                   String[] sourceFields,
                                   String[] targetFields,
                                   Boolean[] enabled,
                                   Map<String, DerivedField> derivedFields) {
        if (sourceFields == null || targetFields == null) {
            return;
        }
        int length = Math.min(sourceFields.length, targetFields.length);
        for (int index = 0; index < length; index++) {
            if (enabled != null && index < enabled.length && Boolean.FALSE.equals(enabled[index])) {
                continue;
            }
            String sourceField = trim(sourceFields[index]);
            String targetField = trim(targetFields[index]);
            if (!StringUtils.hasLength(sourceField) || !StringUtils.hasLength(targetField)) {
                continue;
            }
            LineageFieldMappingRef ref = new LineageFieldMappingRef();
            ref.setProjectId(projectId);
            ref.setShellId(shellId);
            ref.setRootShellId(rootShellId);
            ref.setSourceField(sourceField);
            ref.setTargetField(targetField);
            ref.setStepName(stepMeta.getName());
            ref.setStepType(stepMeta.getTypeId());
            DerivedField derivedField = derivedFields.get(sourceField);
            if (derivedField == null) {
                ref.setMappingType("DIRECT");
                ref.setExpression(sourceField);
                ref.setConfidence(LineageConfidence.HIGH.name());
                ref.setEvidence("{\"source\":\"Kettle StepMeta\",\"index\":" + index + "}");
            } else {
                ref.setMappingType(derivedField.mappingType);
                ref.setExpression(derivedField.expression);
                ref.setConfidence(LineageConfidence.MEDIUM.name());
                ref.setEvidence(derivedField.evidence);
            }
            mappings.add(ref);
        }
    }

    private Map<String, DerivedField> derivedFieldsByName(TransMeta transMeta, StepMeta sinkStep) {
        Map<String, DerivedField> fields = new HashMap<>();
        collectDerivedFields(transMeta, sinkStep, fields, new HashSet<>());
        return fields;
    }

    private void collectDerivedFields(TransMeta transMeta,
                                      StepMeta stepMeta,
                                      Map<String, DerivedField> fields,
                                      Set<StepMeta> visited) {
        if (transMeta == null || stepMeta == null || !visited.add(stepMeta)) {
            return;
        }
        for (StepMeta previousStep : transMeta.findPreviousSteps(stepMeta, true)) {
            addStepDerivedFields(previousStep, fields);
            collectDerivedFields(transMeta, previousStep, fields, visited);
        }
    }

    private void addStepDerivedFields(StepMeta stepMeta, Map<String, DerivedField> fields) {
        StepMetaInterface step = stepMeta.getStepMetaInterface();
        if (step instanceof ConstantMeta meta) {
            for (String fieldName : safe(meta.getFieldName())) {
                putDerived(fields, fieldName, new DerivedField("CONSTANT", fieldName,
                        evidence(stepMeta, "ConstantMeta")));
            }
        } else if (step instanceof GroupByMeta meta) {
            String[] aggregateFields = safe(meta.getAggregateField());
            String[] subjectFields = safe(meta.getSubjectField());
            int[] aggregateTypes = meta.getAggregateType();
            for (int index = 0; index < aggregateFields.length; index++) {
                String fieldName = trim(aggregateFields[index]);
                String subjectField = index < subjectFields.length ? trim(subjectFields[index]) : null;
                String aggregateType = aggregateTypes != null && index < aggregateTypes.length
                        ? GroupByMeta.getTypeDesc(aggregateTypes[index])
                        : "aggregate";
                putDerived(fields, fieldName, new DerivedField("AGGREGATE",
                        aggregateType + "(" + (StringUtils.hasLength(subjectField) ? subjectField : "*") + ")",
                        evidence(stepMeta, "GroupByMeta")));
            }
        } else if (step instanceof CalculatorMeta meta) {
            for (CalculatorMetaFunction calculation : safe(meta.getCalculation())) {
                String fieldName = trim(calculation.getFieldName());
                if (!StringUtils.hasLength(fieldName)) {
                    continue;
                }
                String mappingType = calculation.getCalcType() == CalculatorMetaFunction.CALC_CONSTANT
                        ? "CONSTANT"
                        : "EXPRESSION";
                putDerived(fields, fieldName, new DerivedField(mappingType,
                        calculation.getCalcTypeDesc() + "(" + joinNonBlank(calculation.getFieldA(), calculation.getFieldB(), calculation.getFieldC()) + ")",
                        evidence(stepMeta, "CalculatorMeta")));
            }
        } else if (step instanceof ScriptValuesMetaMod meta) {
            for (String fieldName : safe(meta.getFieldname())) {
                putDerived(fields, fieldName, new DerivedField("EXPRESSION", "javascript:" + fieldName,
                        evidence(stepMeta, "ScriptValuesMetaMod")));
            }
            for (String fieldName : safe(meta.getRename())) {
                putDerived(fields, fieldName, new DerivedField("EXPRESSION", "javascript:" + fieldName,
                        evidence(stepMeta, "ScriptValuesMetaMod")));
            }
        }
    }

    private void putDerived(Map<String, DerivedField> fields, String fieldName, DerivedField derivedField) {
        String normalized = trim(fieldName);
        if (!StringUtils.hasLength(normalized)) {
            return;
        }
        DerivedField existing = fields.get(normalized);
        if (existing == null || existing.mappingType.equals(derivedField.mappingType)) {
            fields.put(normalized, derivedField);
        } else {
            fields.put(normalized, new DerivedField("UNKNOWN", normalized,
                    "{\"source\":\"Kettle upstream steps\",\"reason\":\"conflicting derived field definitions\"}"));
        }
    }

    private String evidence(StepMeta stepMeta, String source) {
        return "{\"source\":\"" + json(source) + "\",\"stepName\":\"" + json(stepMeta.getName()) + "\",\"stepType\":\"" + json(stepMeta.getTypeId()) + "\"}";
    }

    private String[] safe(String[] values) {
        return values == null ? new String[0] : values;
    }

    private CalculatorMetaFunction[] safe(CalculatorMetaFunction[] values) {
        return values == null ? new CalculatorMetaFunction[0] : values;
    }

    private String joinNonBlank(String... values) {
        List<String> nonBlank = new ArrayList<>();
        for (String value : values) {
            String trimmed = trim(value);
            if (StringUtils.hasLength(trimmed)) {
                nonBlank.add(trimmed);
            }
        }
        return String.join(",", nonBlank);
    }

    private String json(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }
}
