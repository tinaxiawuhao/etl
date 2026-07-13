package com.nxin.framework.converter.kettle.transform.lookup;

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
import org.pentaho.di.core.row.value.ValueMetaFactory;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.databaselookup.DatabaseLookupMeta;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
public class DatabaseLookupStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "DatabaseLookupMeta";
    }
    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "DatabaseLookupMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            DatabaseLookupMeta databaseLookupMeta = new DatabaseLookupMeta();
            List<String> searchDbFields = new ArrayList<>(0);
            List<String> searchStreamConditions = new ArrayList<>(0);
            List<String> searchStreamFields = new ArrayList<>(0);
            List<String> searchStreamFields2 = new ArrayList<>(0);
            List<String> returnDbFields = new ArrayList<>(0);
            List<String> returnDbFieldNames = new ArrayList<>(0);
            List<String> returnDbFieldDefaultValues = new ArrayList<>(0);
            List<Integer> returnDbFieldCategory = new ArrayList<>(0);
            String stepName = (String) formAttributes.get("name");
            String schemaName = (String) formAttributes.get("schemaName");
            String tableName = (String) formAttributes.get("tableName");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            int databaseId = getIntValue(formAttributes, "datasource");
            int cacheSize = getIntValue(formAttributes, "cacheSize");
            boolean useCache = getBoolValue(formAttributes, "useCache");
            boolean loadAll = getBoolValue(formAttributes, "loadAll");
            boolean ignoreLookupFailure = getBoolValue(formAttributes, "ignoreLookupFailure");
            boolean multiReturnRecord = getBoolValue(formAttributes, "multiReturnRecord");
            String sortBy = (String) formAttributes.get("sortBy");
            DatabaseMeta databaseMeta = resolveDatabaseMeta(databaseId);
            databaseLookupMeta.setDatabaseMeta(databaseMeta);
            databaseLookupMeta.setTablename(tableName);
            databaseLookupMeta.setSchemaName(schemaName);
            databaseLookupMeta.setCached(useCache);
            databaseLookupMeta.setCacheSize(cacheSize);
            databaseLookupMeta.setLoadingAllDataInCache(loadAll);
            databaseLookupMeta.setEatingRowOnLookupFailure(ignoreLookupFailure);
            databaseLookupMeta.setOrderByClause(sortBy);
            databaseLookupMeta.setFailingOnMultipleResults(multiReturnRecord);
            List<Map<String, String>> searchMappingData = getListValue(formAttributes, "searchMappingData");
            for (Map<String, String> fieldMapping : searchMappingData) {
                searchDbFields.add(fieldMapping.get("target"));
                searchStreamConditions.add(fieldMapping.get("condition"));
                searchStreamFields.add(fieldMapping.get("source"));
                searchStreamFields2.add(fieldMapping.get("source2"));
            }
            List<Map<String, String>> fieldMappingData = getListValue(formAttributes, "fieldMappingData");
            for (Map<String, String> fieldMapping : fieldMappingData) {
                returnDbFields.add(fieldMapping.get("target"));
                returnDbFieldNames.add(fieldMapping.get("fieldName"));
                returnDbFieldDefaultValues.add(fieldMapping.get("defaultValue"));
                returnDbFieldCategory.add(ValueMetaFactory.getIdForValueMeta(fieldMapping.get("category")));
            }
            databaseLookupMeta.setTableKeyField(searchDbFields.toArray(new String[0]));
            databaseLookupMeta.setKeyCondition(searchStreamConditions.toArray(new String[0]));
            databaseLookupMeta.setStreamKeyField1(searchStreamFields.toArray(new String[0]));
            databaseLookupMeta.setStreamKeyField2(searchStreamFields2.toArray(new String[0]));
            databaseLookupMeta.setReturnValueDefault(returnDbFieldDefaultValues.toArray(new String[0]));
            databaseLookupMeta.setReturnValueDefaultType(returnDbFieldCategory.stream().mapToInt(Integer::valueOf).toArray());
            databaseLookupMeta.setReturnValueField(returnDbFields.toArray(new String[0]));
            databaseLookupMeta.setReturnValueNewName(returnDbFieldNames.toArray(new String[0]));


            StepMeta stepMeta = new StepMeta(stepName, databaseLookupMeta);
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
