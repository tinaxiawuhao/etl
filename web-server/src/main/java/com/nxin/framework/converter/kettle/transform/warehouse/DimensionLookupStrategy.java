package com.nxin.framework.converter.kettle.transform.warehouse;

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
import org.pentaho.di.trans.steps.dimensionlookup.DimensionLookupMeta;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@Component
public class DimensionLookupStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "DimensionLookupMeta";
    }
    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "DimensionLookupMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            DimensionLookupMeta dimensionLookupMeta = new DimensionLookupMeta();
            List<String> searchDbFields = new ArrayList<>(0);
            List<String> searchStreamFields = new ArrayList<>(0);
            List<String> dbFields = new ArrayList<>(0);
            List<String> streamFields = new ArrayList<>(0);
            List<Integer> updateFields = new ArrayList<>(0);
            String stepName = (String) formAttributes.get("name");
            boolean update = getBoolValue(formAttributes, "update");
            String schemaName = (String) formAttributes.get("schemaName");
            String tableName = (String) formAttributes.get("tableName");
            int databaseId = getIntValue(formAttributes, "datasource");
            int commitSize;
            if (ObjectUtils.isEmpty(formAttributes.get("commitSize"))) {
                commitSize = 0;
            } else {
                commitSize = getIntValue(formAttributes, "commitSize");
            }
            boolean preloadingCache = getBoolValue(formAttributes, "preloadingCache");
            int cacheSize;
            if (ObjectUtils.isEmpty(formAttributes.get("cacheSize"))) {
                cacheSize = -1;
            } else {
                cacheSize = getIntValue(formAttributes, "cacheSize");
            }
            String key = (String) formAttributes.get("key");
            String keyRename = (String) formAttributes.get("keyRename");
            String keyGenerateType = (String) formAttributes.get("keyGenerateType");
            String sequence = (String) formAttributes.get("sequence");
            String versionField = (String) formAttributes.get("versionField");
            String dateField = (String) formAttributes.get("dateField");
            String dateFrom = (String) formAttributes.get("dateFrom");
            String dateTo = (String) formAttributes.get("dateTo");
            int minYear;
            if (ObjectUtils.isEmpty(formAttributes.get("minYear"))) {
                minYear = 0;
            } else {
                minYear = getIntValue(formAttributes, "minYear");
            }
            boolean useAltStartDate = getBoolValue(formAttributes, "useAltStartDate");
            String altStartDate = (String) formAttributes.get("altStartDate");
            String altStartDateField = (String) formAttributes.get("altStartDateField");
            int maxYear;
            if (ObjectUtils.isEmpty(formAttributes.get("maxYear"))) {
                maxYear = 2199;
            } else {
                maxYear = getIntValue(formAttributes, "maxYear");
            }
            dimensionLookupMeta.setUpdate(update);
            dimensionLookupMeta.setPreloadingCache(preloadingCache);
            dimensionLookupMeta.setCacheSize(cacheSize);
            dimensionLookupMeta.setKeyField(key);
            dimensionLookupMeta.setKeyRename(keyRename);
            dimensionLookupMeta.setTechKeyCreation(keyGenerateType);
            if (DimensionLookupMeta.CREATION_METHOD_AUTOINC.equals(keyGenerateType)) {
                dimensionLookupMeta.setAutoIncrement(true);
                dimensionLookupMeta.setSequenceName(null);
            } else if (DimensionLookupMeta.CREATION_METHOD_SEQUENCE.equals(keyGenerateType)) {
                dimensionLookupMeta.setAutoIncrement(false);
                dimensionLookupMeta.setSequenceName(sequence);
            } else if (DimensionLookupMeta.CREATION_METHOD_TABLEMAX.equals(keyGenerateType)) {
                dimensionLookupMeta.setAutoIncrement(false);
                dimensionLookupMeta.setSequenceName(null);
            }
            dimensionLookupMeta.setVersionField(versionField);
            dimensionLookupMeta.setDateField(dateField);
            dimensionLookupMeta.setDateFrom(dateFrom);
            dimensionLookupMeta.setMinYear(minYear);
            dimensionLookupMeta.setUsingStartDateAlternative(useAltStartDate);
            if (StringUtils.hasLength(altStartDate)) {
                dimensionLookupMeta.setStartDateAlternative(Integer.parseInt(altStartDate));
            }
            dimensionLookupMeta.setStartDateFieldName(altStartDateField);
            dimensionLookupMeta.setDateTo(dateTo);
            dimensionLookupMeta.setMaxYear(maxYear);
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            DatabaseMeta databaseMeta = resolveDatabaseMeta(databaseId);
            dimensionLookupMeta.setTableName(tableName);
            dimensionLookupMeta.setSchemaName(schemaName);
            dimensionLookupMeta.setCommitSize(commitSize);
            dimensionLookupMeta.setDatabaseMeta(databaseMeta);
            List<Map<String, String>> searchMappingData = getListValue(formAttributes, "searchMappingData");
            for (Map<String, String> fieldMapping : searchMappingData) {
                searchDbFields.add(fieldMapping.get("target"));
                searchStreamFields.add(fieldMapping.get("source"));
            }
            dimensionLookupMeta.setKeyLookup(searchDbFields.toArray(new String[0]));
            dimensionLookupMeta.setKeyStream(searchStreamFields.toArray(new String[0]));
            List<Map<String, Object>> fieldMappingData = getListValue(formAttributes, "fieldMappingData");
            for (Map<String, Object> fieldMapping : fieldMappingData) {
                dbFields.add((String) fieldMapping.get("target"));
                streamFields.add((String) fieldMapping.get("source"));
                if (update) {
                    updateFields.add(getIntValue(fieldMapping, "updateType"));
                }
            }
            dimensionLookupMeta.setFieldLookup(dbFields.toArray(new String[0]));
            dimensionLookupMeta.setFieldStream(streamFields.toArray(new String[0]));
            dimensionLookupMeta.setFieldUpdate(updateFields.stream().mapToInt(Integer::intValue).toArray());
            StepMeta stepMeta = new StepMeta(stepName, dimensionLookupMeta);
            dimensionLookupMeta.getXML();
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
