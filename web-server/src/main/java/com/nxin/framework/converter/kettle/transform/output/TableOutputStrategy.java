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
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.core.encryption.Encr;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.tableoutput.TableOutputMeta;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
public class TableOutputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "TableOutputMeta";
    }
    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "TableOutputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            TableOutputMeta tableOutputMeta = new TableOutputMeta();
            List<String> dbFields = new ArrayList<>(0);
            List<String> streamFields = new ArrayList<>(0);
            String stepName = (String) formAttributes.get("name");
            String schemaName = (String) formAttributes.get("schemaName");
            String tableName = (String) formAttributes.get("tableName");
            int databaseId = getIntValue(formAttributes, "datasource");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            int commitSize;
            if (ObjectUtils.isEmpty(formAttributes.get("commitSize"))) {
                commitSize = 0;
            } else {
                commitSize = getIntValue(formAttributes, "commitSize");
            }
            boolean truncateTable = getBoolValue(formAttributes, "truncateTable");
            boolean ignoreError = getBoolValue(formAttributes, "ignoreError");
            boolean specifies = getBoolValue(formAttributes, "specifies");
            boolean isPartitioningEnabled = getBoolValue(formAttributes, "isPartitioningEnabled");
            boolean useBatchUpdate = getBoolValue(formAttributes, "useBatchUpdate");
            boolean returningGeneratedKeys = getBoolValue(formAttributes, "returningGeneratedKeys");
            String generatedKeyField = (String) formAttributes.get("generatedKeyField");
            DatabaseMeta databaseMeta = resolveDatabaseMeta(databaseId);
            tableOutputMeta.setTableName(tableName);
            tableOutputMeta.setSchemaName(schemaName);
            tableOutputMeta.setCommitSize(commitSize);
            tableOutputMeta.setDatabaseMeta(databaseMeta);
            tableOutputMeta.setTruncateTable(truncateTable);
            tableOutputMeta.setIgnoreErrors(ignoreError);
            tableOutputMeta.setSpecifyFields(specifies);
            tableOutputMeta.setPartitioningEnabled(isPartitioningEnabled);
            tableOutputMeta.setUseBatchUpdate(useBatchUpdate);
            tableOutputMeta.setReturningGeneratedKeys(returningGeneratedKeys);
            tableOutputMeta.metaSetReturningGeneratedKeys(generatedKeyField);
            List<Map<String, String>> fieldMappingData = getListValue(formAttributes, "fieldMappingData");
            for (Map<String, String> fieldMapping : fieldMappingData) {
                dbFields.add(fieldMapping.get("target"));
                streamFields.add(fieldMapping.get("source"));
            }
            tableOutputMeta.setFieldDatabase(dbFields.toArray(new String[0]));
            tableOutputMeta.setFieldStream(streamFields.toArray(new String[0]));
            StepMeta stepMeta = new StepMeta(stepName, tableOutputMeta);
            stepMeta.setCopies(parallel);
            mxGeometry geometry = cell.getGeometry();
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);
            return new ResponseMeta(cell.getId(), stepMeta, databaseMeta, null);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {

    }
}
