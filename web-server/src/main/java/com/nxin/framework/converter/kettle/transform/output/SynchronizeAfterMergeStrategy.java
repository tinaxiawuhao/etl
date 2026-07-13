package com.nxin.framework.converter.kettle.transform.output;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.entity.basic.Datasource;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.utils.DatabaseMetaUtils;
import org.w3c.dom.Element;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.core.encryption.Encr;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.synchronizeaftermerge.SynchronizeAfterMergeMeta;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@Component
public class SynchronizeAfterMergeStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "SynchronizeAfterMergeMeta";
    }
    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "SynchronizeAfterMergeMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            SynchronizeAfterMergeMeta synchronizeAfterMergeMeta = new SynchronizeAfterMergeMeta();
            List<String> searchDbFields = new ArrayList<>(0);
            List<String> searchStreamConditions = new ArrayList<>(0);
            List<String> searchStreamFields = new ArrayList<>(0);
            List<String> searchStreamFields2 = new ArrayList<>(0);
            List<String> dbFields = new ArrayList<>(0);
            List<String> streamFields = new ArrayList<>(0);
            List<Boolean> streamFieldUpdates = new ArrayList<>(0);
            String stepName = (String) formAttributes.get("name");
            String schemaName = (String) formAttributes.get("schemaName");
            String tableName = (String) formAttributes.get("tableName");
            int databaseId = getIntValue(formAttributes, "datasource");
            int commit;
            if (ObjectUtils.isEmpty(formAttributes.get("commit"))) {
                commit = 0;
            } else {
                commit = getIntValue(formAttributes, "commit");
            }
            boolean batch = getBoolValue(formAttributes, "batch");
            boolean tableNameInField = getBoolValue(formAttributes, "tableNameInField");
            String tableField = (String) formAttributes.get("tableField");
            String operationField = (String) formAttributes.get("operationField");
            String orderInsert = (String) formAttributes.get("orderInsert");
            String orderUpdate = (String) formAttributes.get("orderUpdate");
            String orderDelete = (String) formAttributes.get("orderDelete");
            boolean performLookup = getBoolValue(formAttributes, "performLookup");

            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            DatabaseMeta databaseMeta = resolveDatabaseMeta(databaseId);
            synchronizeAfterMergeMeta.setDatabaseMeta(databaseMeta);
            synchronizeAfterMergeMeta.setTableName(tableName);
            synchronizeAfterMergeMeta.setSchemaName(schemaName);
            synchronizeAfterMergeMeta.setCommitSize(commit);
            synchronizeAfterMergeMeta.setUseBatchUpdate(batch);
            synchronizeAfterMergeMeta.settablenameInField(tableNameInField);
            synchronizeAfterMergeMeta.settablenameField(tableField);
            synchronizeAfterMergeMeta.setOperationOrderField(operationField);
            synchronizeAfterMergeMeta.setOrderInsert(orderInsert);
            synchronizeAfterMergeMeta.setOrderUpdate(orderUpdate);
            synchronizeAfterMergeMeta.setOrderDelete(orderDelete);
            synchronizeAfterMergeMeta.setPerformLookup(performLookup);

            List<Map<String, String>> searchMappingData = getListValue(formAttributes, "searchMappingData");
            for (Map<String, String> fieldMapping : searchMappingData) {
                searchDbFields.add(fieldMapping.get("target"));
                searchStreamConditions.add(fieldMapping.get("condition"));
                searchStreamFields.add(fieldMapping.get("source"));
                searchStreamFields2.add(fieldMapping.get("source2"));
            }
            List<Map<String, String>> fieldMappingData = getListValue(formAttributes, "fieldMappingData");
            for (Map<String, String> fieldMapping : fieldMappingData) {
                dbFields.add(fieldMapping.get("target"));
                streamFields.add(fieldMapping.get("source"));
                if ("Y".equals(fieldMapping.get("update"))) {
                    streamFieldUpdates.add(true);
                } else {
                    streamFieldUpdates.add(false);
                }
            }
            synchronizeAfterMergeMeta.setKeyLookup(searchDbFields.toArray(new String[0]));
            synchronizeAfterMergeMeta.setKeyCondition(searchStreamConditions.toArray(new String[0]));
            synchronizeAfterMergeMeta.setKeyStream(searchStreamFields.toArray(new String[0]));
            synchronizeAfterMergeMeta.setKeyStream2(searchStreamFields2.toArray(new String[0]));

            synchronizeAfterMergeMeta.setUpdateLookup(dbFields.toArray(new String[0]));
            synchronizeAfterMergeMeta.setUpdateStream(streamFields.toArray(new String[0]));
            synchronizeAfterMergeMeta.setUpdate(streamFieldUpdates.toArray(new Boolean[0]));
            StepMeta stepMeta = new StepMeta(stepName, synchronizeAfterMergeMeta);
            mxGeometry geometry = cell.getGeometry();
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);
            stepMeta.setCopies(parallel);
            return new ResponseMeta(cell.getId(), stepMeta, databaseMeta, null);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {

    }
}
