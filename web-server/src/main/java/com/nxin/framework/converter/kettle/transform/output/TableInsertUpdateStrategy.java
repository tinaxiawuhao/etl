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
import org.pentaho.di.trans.steps.insertupdate.InsertUpdateMeta;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
public class TableInsertUpdateStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "InsertUpdateMeta";
    }
    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "InsertUpdateMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            InsertUpdateMeta insertUpdateMeta = new InsertUpdateMeta();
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
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            int databaseId = getIntValue(formAttributes, "datasource");
            int commitSize;
            if (ObjectUtils.isEmpty(formAttributes.get("commitSize"))) {
                commitSize = 0;
            } else {
                commitSize = getIntValue(formAttributes, "commitSize");
            }
            boolean noUpdating = getBoolValue(formAttributes, "noUpdating");
            DatabaseMeta databaseMeta = resolveDatabaseMeta(databaseId);
            insertUpdateMeta.setTableName(tableName);
            insertUpdateMeta.setSchemaName(schemaName);
            insertUpdateMeta.setCommitSize(String.valueOf(commitSize));
            insertUpdateMeta.setDatabaseMeta(databaseMeta);
            insertUpdateMeta.setUpdateBypassed(noUpdating);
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
            insertUpdateMeta.setKeyLookup(searchDbFields.toArray(new String[0]));
            insertUpdateMeta.setKeyCondition(searchStreamConditions.toArray(new String[0]));
            insertUpdateMeta.setKeyStream(searchStreamFields.toArray(new String[0]));
            insertUpdateMeta.setKeyStream2(searchStreamFields2.toArray(new String[0]));

            insertUpdateMeta.setUpdateLookup(dbFields.toArray(new String[0]));
            insertUpdateMeta.setUpdateStream(streamFields.toArray(new String[0]));
            insertUpdateMeta.setUpdate(streamFieldUpdates.toArray(new Boolean[0]));
            StepMeta stepMeta = new StepMeta(stepName, insertUpdateMeta);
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
