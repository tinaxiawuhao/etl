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
import org.pentaho.di.trans.steps.combinationlookup.CombinationLookupMeta;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@Component
public class CombinationLookupStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "CombinationLookupMeta";
    }
    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "CombinationLookupMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            CombinationLookupMeta combinationLookupMeta = new CombinationLookupMeta();
            List<String> dbFields = new ArrayList<>(0);
            List<String> streamFields = new ArrayList<>(0);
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
            int cacheSize;
            if (ObjectUtils.isEmpty(formAttributes.get("cacheSize"))) {
                cacheSize = 0;
            } else {
                cacheSize = getIntValue(formAttributes, "cacheSize");
            }
            boolean preloadCache = getBoolValue(formAttributes, "preloadCache");
            String key = (String) formAttributes.get("key");
            String keyGenerateType = (String) formAttributes.get("keyGenerateType");
            String sequence = (String) formAttributes.get("key");
            boolean replace = getBoolValue(formAttributes, "replace");
            boolean useHash = getBoolValue(formAttributes, "useHash");
            String hashField = (String) formAttributes.get("hashField");
            String lastUpdateField = (String) formAttributes.get("lastUpdateField");
            combinationLookupMeta.setCacheSize(cacheSize);
            combinationLookupMeta.setPreloadCache(preloadCache);
            combinationLookupMeta.setTechnicalKeyField(key);
            combinationLookupMeta.setTechKeyCreation(keyGenerateType);
            if (CombinationLookupMeta.CREATION_METHOD_AUTOINC.equals(keyGenerateType)) {
                combinationLookupMeta.setUseAutoinc(true);
                combinationLookupMeta.setSequenceFrom(null);
            } else if (CombinationLookupMeta.CREATION_METHOD_SEQUENCE.equals(keyGenerateType)) {
                combinationLookupMeta.setUseAutoinc(false);
                combinationLookupMeta.setSequenceFrom(sequence);
            } else if (CombinationLookupMeta.CREATION_METHOD_TABLEMAX.equals(keyGenerateType)) {
                combinationLookupMeta.setUseAutoinc(false);
                combinationLookupMeta.setSequenceFrom(null);
            }
            combinationLookupMeta.setReplaceFields(replace);
            combinationLookupMeta.setUseHash(useHash);
            combinationLookupMeta.setHashField(hashField);
            combinationLookupMeta.setLastUpdateField(lastUpdateField);

            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            DatabaseMeta databaseMeta = resolveDatabaseMeta(databaseId);
            combinationLookupMeta.setTablename(tableName);
            combinationLookupMeta.setSchemaName(schemaName);
            combinationLookupMeta.setCommitSize(commit);
            combinationLookupMeta.setDatabaseMeta(databaseMeta);
            List<Map<String, String>> fieldMappingData = getListValue(formAttributes, "fieldMappingData");
            for (Map<String, String> fieldMapping : fieldMappingData) {
                dbFields.add(fieldMapping.get("target"));
                streamFields.add(fieldMapping.get("source"));
            }
            combinationLookupMeta.setKeyLookup(streamFields.toArray(new String[0]));
            combinationLookupMeta.setKeyField(dbFields.toArray(new String[0]));
            StepMeta stepMeta = new StepMeta(stepName, combinationLookupMeta);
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
