package com.nxin.framework.service.lineage;

import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.core.exception.KettleStepException;
import org.pentaho.di.lineage.TransDataLineage;
import org.pentaho.di.trans.DatabaseImpact;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.StepMetaInterface;
import org.pentaho.di.trans.steps.databasejoin.DatabaseJoinMeta;
import org.pentaho.di.trans.steps.databaselookup.DatabaseLookupMeta;
import org.pentaho.di.trans.steps.delete.DeleteMeta;
import org.pentaho.di.trans.steps.insertupdate.InsertUpdateMeta;
import org.pentaho.di.trans.steps.sql.ExecSQLMeta;
import org.pentaho.di.trans.steps.synchronizeaftermerge.SynchronizeAfterMergeMeta;
import org.pentaho.di.trans.steps.tableinput.TableInputMeta;
import org.pentaho.di.trans.steps.tableoutput.TableOutputMeta;
import org.pentaho.di.trans.steps.update.UpdateMeta;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import com.nxin.framework.service.trace.LineageFieldMappingAnalyzer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class KettleLineageAnalyzer {
    @Autowired
    private LineageFieldMappingAnalyzer lineageFieldMappingAnalyzer;

    /**
     * 记录步骤名称和类型，用于填充 LineageRelationRef 的 stepName / stepType
     */
    record StepInfo(String name, String type) {}

    public LineageAnalysisResult analyze(Long shellId, Long projectId, Long rootShellId, TransMeta transMeta) throws KettleStepException {
        List<DatabaseImpact> impacts = new ArrayList<>();
        transMeta.analyseImpact(impacts, null);
        Map<String, String> stepTypeMap = buildStepTypeMap(transMeta);
        LineageAnalysisResult result = fromDatabaseImpacts(shellId, projectId, rootShellId, impacts, stepTypeMap);
        mergeStepTables(result, shellId, projectId, rootShellId, transMeta);
        if (lineageFieldMappingAnalyzer != null) {
            result.getFieldMappings().addAll(lineageFieldMappingAnalyzer.analyze(shellId, projectId, rootShellId, transMeta));
        }
        try {
            TransDataLineage lineage = new TransDataLineage(transMeta);
            lineage.calculateLineage();
        } catch (Exception ignored) {
            // Field lineage varies by plugin support. Table lineage remains useful when this fails.
        }
        return result;
    }

    private Map<String, String> buildStepTypeMap(TransMeta transMeta) {
        Map<String, String> map = new LinkedHashMap<>();
        for (StepMeta stepMeta : transMeta.getSteps()) {
            map.put(stepMeta.getName(), stepMeta.getTypeId());
        }
        return map;
    }

    private void mergeStepTables(LineageAnalysisResult result, Long shellId, Long projectId, Long rootShellId, TransMeta transMeta) {
        Map<LineageAssetRef, StepInfo> readSteps = new LinkedHashMap<>();
        Map<LineageAssetRef, StepInfo> writeSteps = new LinkedHashMap<>();
        for (StepMeta stepMeta : transMeta.getSteps()) {
            StepMetaInterface step = stepMeta.getStepMetaInterface();
            StepInfo stepInfo = new StepInfo(stepMeta.getName(), stepMeta.getTypeId());
            if (step instanceof TableInputMeta meta) {
                addSqlTablesWithStep(readSteps, projectId, meta.getDatabaseMeta(), meta.getSQL(), stepInfo);
            } else if (step instanceof DatabaseJoinMeta meta) {
                addSqlTablesWithStep(readSteps, projectId, meta.getDatabaseMeta(), meta.getSql(), stepInfo);
            } else if (step instanceof DatabaseLookupMeta meta) {
                addTableWithStep(readSteps, projectId, meta.getDatabaseMeta(), withSchema(meta.getDatabaseMeta(), meta.getSchemaName(), meta.getTableName()), stepInfo);
            } else if (step instanceof TableOutputMeta meta) {
                addTableWithStep(writeSteps, projectId, meta.getDatabaseMeta(), withSchema(meta.getDatabaseMeta(), meta.getSchemaName(), meta.getTableName()), stepInfo);
            } else if (step instanceof InsertUpdateMeta meta) {
                addTableWithStep(writeSteps, projectId, meta.getDatabaseMeta(), withSchema(meta.getDatabaseMeta(), meta.getSchemaName(), meta.getTableName()), stepInfo);
            } else if (step instanceof UpdateMeta meta) {
                addTableWithStep(writeSteps, projectId, meta.getDatabaseMeta(), withSchema(meta.getDatabaseMeta(), meta.getSchemaName(), meta.getTableName()), stepInfo);
            } else if (step instanceof DeleteMeta meta) {
                addTableWithStep(writeSteps, projectId, meta.getDatabaseMeta(), withSchema(meta.getDatabaseMeta(), meta.getSchemaName(), meta.getTableName()), stepInfo);
            } else if (step instanceof SynchronizeAfterMergeMeta meta) {
                addTableWithStep(writeSteps, projectId, meta.getDatabaseMeta(), withSchema(meta.getDatabaseMeta(), meta.getSchemaName(), meta.getTableName()), stepInfo);
            } else if (step instanceof ExecSQLMeta meta) {
                addExecSqlTablesWithStep(readSteps, writeSteps, projectId, meta.getDatabaseMeta(), meta.getSql(), stepInfo);
            }
        }
        appendAssets(result, readSteps.keySet());
        appendAssets(result, writeSteps.keySet());
        appendRelations(result, readSteps, writeSteps, shellId, projectId, rootShellId, "{\"source\":\"Kettle StepMeta\"}");
    }

    public LineageAnalysisResult fromDatabaseImpacts(Long shellId, Long projectId, Long rootShellId, List<DatabaseImpact> impacts, Map<String, String> stepTypeMap) {
        LineageAnalysisResult result = new LineageAnalysisResult();
        Map<LineageAssetRef, StepInfo> readSteps = new LinkedHashMap<>();
        Map<LineageAssetRef, StepInfo> writeSteps = new LinkedHashMap<>();
        for (DatabaseImpact impact : impacts) {
            if (!StringUtils.hasLength(impact.getTable())) {
                continue;
            }
            LineageAssetRef asset = LineageAssetRef.databaseTable(projectId, impact.getDatabaseName(), impact.getTable());
            StepInfo stepInfo = new StepInfo(
                    impact.getStepName(),
                    stepTypeMap != null ? stepTypeMap.getOrDefault(impact.getStepName(), null) : null);
            if (isRead(impact.getType())) {
                readSteps.putIfAbsent(asset, stepInfo);
            }
            if (isWrite(impact.getType())) {
                writeSteps.putIfAbsent(asset, stepInfo);
            }
        }
        appendAssets(result, readSteps.keySet());
        appendAssets(result, writeSteps.keySet());
        appendRelations(result, readSteps, writeSteps, shellId, projectId, rootShellId, "{\"source\":\"TransMeta.analyseImpact\"}");
        return result;
    }

    private void appendAssets(LineageAnalysisResult result, Set<LineageAssetRef> assets) {
        for (LineageAssetRef asset : assets) {
            if (!result.getAssets().contains(asset)) {
                result.getAssets().add(asset);
            }
        }
    }

    private void appendRelations(LineageAnalysisResult result,
                                 Map<LineageAssetRef, StepInfo> readSteps,
                                 Map<LineageAssetRef, StepInfo> writeSteps,
                                 Long shellId, Long projectId, Long rootShellId, String evidence) {
        for (Map.Entry<LineageAssetRef, StepInfo> readEntry : readSteps.entrySet()) {
            LineageAssetRef source = readEntry.getKey();
            for (Map.Entry<LineageAssetRef, StepInfo> writeEntry : writeSteps.entrySet()) {
                LineageAssetRef target = writeEntry.getKey();
                StepInfo writeStepInfo = writeEntry.getValue();
                if (source.equals(target) || containsRelation(result, source, target)) {
                    continue;
                }
                LineageRelationRef relation = new LineageRelationRef();
                relation.setSourceAssetKey(source.getAssetKey());
                relation.setTargetAssetKey(target.getAssetKey());
                relation.setShellId(shellId);
                relation.setRootShellId(rootShellId);
                relation.setProjectId(projectId);
                if (writeStepInfo != null) {
                    relation.setStepName(writeStepInfo.name());
                    relation.setStepType(writeStepInfo.type());
                }
                relation.setEvidence(evidence);
                result.getRelations().add(relation);
            }
        }
    }

    private boolean containsRelation(LineageAnalysisResult result, LineageAssetRef source, LineageAssetRef target) {
        return result.getRelations().stream().anyMatch(relation ->
                source.getAssetKey().equals(relation.getSourceAssetKey())
                        && target.getAssetKey().equals(relation.getTargetAssetKey()));
    }

    private void addSqlTablesWithStep(Map<LineageAssetRef, StepInfo> assets, Long projectId, DatabaseMeta databaseMeta, String sql, StepInfo stepInfo) {
        if (!StringUtils.hasLength(sql)) {
            return;
        }
        try {
            for (String table : TablesNamesFinder.findTables(sql)) {
                addTableWithStep(assets, projectId, databaseMeta, table, stepInfo);
            }
        } catch (JSQLParserException ignored) {
            // Dynamic SQL can contain Kettle variables that JSQLParser cannot parse.
        }
    }

    private void addExecSqlTablesWithStep(Map<LineageAssetRef, StepInfo> readSteps, Map<LineageAssetRef, StepInfo> writeSteps,
                                          Long projectId, DatabaseMeta databaseMeta, String sql, StepInfo stepInfo) {
        if (!StringUtils.hasLength(sql)) {
            return;
        }
        String normalized = sql.stripLeading().toLowerCase(Locale.ROOT);
        Map<LineageAssetRef, StepInfo> target = normalized.startsWith("select") ? readSteps : writeSteps;
        addSqlTablesWithStep(target, projectId, databaseMeta, sql, stepInfo);
    }

    private void addTableWithStep(Map<LineageAssetRef, StepInfo> assets, Long projectId, DatabaseMeta databaseMeta, String table, StepInfo stepInfo) {
        if (!StringUtils.hasLength(table)) {
            return;
        }
        String normalized = table.replace("`", "").replace("\"", "").trim();
        if (StringUtils.hasLength(normalized)) {
            LineageAssetRef ref = LineageAssetRef.databaseTable(projectId, databaseName(databaseMeta), normalized);
            assets.putIfAbsent(ref, stepInfo);
        }
    }

    private String databaseName(DatabaseMeta databaseMeta) {
        return databaseMeta == null ? null : databaseMeta.getName();
    }

    private String withSchema(DatabaseMeta databaseMeta, String schemaName, String tableName) {
        if (!StringUtils.hasLength(schemaName)) {
            return tableName;
        }
        if (databaseMeta != null && schemaName.equals(databaseMeta.getDatabaseName())) {
            return tableName;
        }
        return schemaName + "." + tableName;
    }

    private boolean isRead(int type) {
        return type == DatabaseImpact.TYPE_IMPACT_READ || type == DatabaseImpact.TYPE_IMPACT_READ_WRITE;
    }

    private boolean isWrite(int type) {
        return type == DatabaseImpact.TYPE_IMPACT_WRITE
                || type == DatabaseImpact.TYPE_IMPACT_READ_WRITE
                || type == DatabaseImpact.TYPE_IMPACT_UPDATE
                || type == DatabaseImpact.TYPE_IMPACT_DELETE
                || type == DatabaseImpact.TYPE_IMPACT_TRUNCATE;
    }
}
