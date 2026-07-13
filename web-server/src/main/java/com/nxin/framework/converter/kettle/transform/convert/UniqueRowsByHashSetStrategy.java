package com.nxin.framework.converter.kettle.transform.convert;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.enums.Constant;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.uniquerowsbyhashset.UniqueRowsByHashSetMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class UniqueRowsByHashSetStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "UniqueRowsByHashSetMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "UniqueRowsByHashSetMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            UniqueRowsByHashSetMeta uniqueRowsByHashSetMeta = new UniqueRowsByHashSetMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            Boolean useStorageValue = getBoolValue(formAttributes, "useStorageValue");
            Boolean useRedirect = getBoolValue(formAttributes, "useRedirect");
            String error = (String) formAttributes.get("error");
            List<String> fieldList = new ArrayList<>(0);
            List<Map<String, Object>> fieldMappingData = getListValue(formAttributes, "parameters");
            for (Map<String, Object> fieldMapping : fieldMappingData) {
                fieldList.add((String) fieldMapping.get("field"));
            }
            uniqueRowsByHashSetMeta.setStoreValues(useStorageValue);
            uniqueRowsByHashSetMeta.setRejectDuplicateRow(useRedirect);
            uniqueRowsByHashSetMeta.setErrorDescription(error);
            uniqueRowsByHashSetMeta.setCompareFields(fieldList.toArray(new String[0]));
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            StepMeta stepMeta = new StepMeta(stepName, uniqueRowsByHashSetMeta);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            stepMeta.setCopies(parallel);
            mxGeometry geometry = cell.getGeometry();
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);
            return new ResponseMeta(cell.getId(), stepMeta, null, null);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {

    }
}
