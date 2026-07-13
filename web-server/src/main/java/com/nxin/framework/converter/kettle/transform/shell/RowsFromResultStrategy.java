package com.nxin.framework.converter.kettle.transform.shell;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.row.value.ValueMetaFactory;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.rowsfromresult.RowsFromResultMeta;
import org.springframework.util.ObjectUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class RowsFromResultStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "RowsFromResultMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "RowsFromResultMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            RowsFromResultMeta rowsFromResultMeta = new RowsFromResultMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            List<String> fieldList = new ArrayList<>(0);
            List<Integer> categoryList = new ArrayList<>(0);
            List<Integer> lengthValueList = new ArrayList<>(0);
            List<Integer> accuracyList = new ArrayList<>(0);
            List<Map<String, Object>> fieldMappingData = getListValue(formAttributes, "parameters");
            for (Map<String, Object> fieldMapping : fieldMappingData) {
                fieldList.add((String) fieldMapping.get("field"));
                if (!ObjectUtils.isEmpty(fieldMapping.get("category"))) {
                    categoryList.add(ValueMetaFactory.getIdForValueMeta((String) fieldMapping.get("category")));
                } else {
                    categoryList.add(ValueMetaFactory.getIdForValueMeta("String"));
                }
                if (!ObjectUtils.isEmpty(fieldMapping.get("lengthValue"))) {
                    lengthValueList.add(getIntValue(fieldMapping, "lengthValue"));
                } else {
                    lengthValueList.add(-1);
                }
                if (!ObjectUtils.isEmpty(fieldMapping.get("accuracy"))) {
                    accuracyList.add(getIntValue(fieldMapping, "accuracy"));
                } else {
                    accuracyList.add(-1);
                }
            }
            rowsFromResultMeta.setFieldname(fieldList.toArray(new String[0]));
            rowsFromResultMeta.setType(categoryList.stream().mapToInt(Integer::valueOf).toArray());
            rowsFromResultMeta.setLength(lengthValueList.stream().mapToInt(Integer::valueOf).toArray());
            rowsFromResultMeta.setPrecision(accuracyList.stream().mapToInt(Integer::valueOf).toArray());
            StepMeta stepMeta = new StepMeta(stepName, rowsFromResultMeta);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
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
