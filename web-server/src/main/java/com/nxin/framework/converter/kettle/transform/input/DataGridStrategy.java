package com.nxin.framework.converter.kettle.transform.input;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.utils.BooleanUtils;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.datagrid.DataGridMeta;
import org.springframework.util.ObjectUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
public class DataGridStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "DataGridMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "DataGridMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            DataGridMeta dataGridMeta = new DataGridMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            List<String> fieldList = new ArrayList<>(0);
            List<String> categoryList = new ArrayList<>(0);
            List<String> formatList = new ArrayList<>(0);
            List<Integer> lengthValueList = new ArrayList<>(0);
            List<Integer> accuracyList = new ArrayList<>(0);
            List<String> currencyList = new ArrayList<>(0);
            List<String> decimalList = new ArrayList<>(0);
            List<String> groupByList = new ArrayList<>(0);
            List<Boolean> emptyValueList = new ArrayList<>(0);
            List<String> fieldNullIfList = new ArrayList<>(0);
            List<List<String>> dynamicValueList = new ArrayList<>(0);
            List<Map<String, Object>> fieldMappingData = getListValue(formAttributes, "parameters");
            for (Map<String, Object> fieldMapping : fieldMappingData) {
                fieldList.add((String) fieldMapping.get("field"));
                categoryList.add((String) fieldMapping.get("category"));
                formatList.add((String) fieldMapping.get("formatValue"));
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
                currencyList.add((String) fieldMapping.get("currency"));
                decimalList.add((String) fieldMapping.get("decimal"));
                groupByList.add((String) fieldMapping.get("groupBy"));
                if ("Y".equals(fieldMapping.get("emptyValue"))) {
                    emptyValueList.add(true);
                    fieldNullIfList.add("Y");
                } else {
                    emptyValueList.add(false);
                    fieldNullIfList.add("N");
                }
            }
            List<Map<String, Object>> dynamicValues = getListValue(formAttributes, "dynamicValues");
            for (Map<String, Object> dynamicValue : dynamicValues) {
                dynamicValueList.add(dynamicValue.values().stream().map(dv -> dv.toString()).collect(Collectors.toList()));
            }
            dataGridMeta.setCurrency(currencyList.toArray(new String[0]));
            dataGridMeta.setDecimal(decimalList.toArray(new String[0]));
            dataGridMeta.setEmptyString(emptyValueList.stream().collect(BooleanUtils.TO_BOOLEAN_ARRAY));
            dataGridMeta.setFieldFormat(formatList.toArray(new String[0]));
            dataGridMeta.setFieldLength(lengthValueList.stream().mapToInt(Integer::valueOf).toArray());
            dataGridMeta.setFieldName(fieldList.toArray(new String[0]));
            dataGridMeta.setFieldPrecision(accuracyList.stream().mapToInt(Integer::valueOf).toArray());
            dataGridMeta.setFieldType(categoryList.toArray(new String[0]));
            dataGridMeta.setGroup(groupByList.toArray(new String[0]));
            dataGridMeta.setFieldNullIf(fieldNullIfList.toArray(new String[0]));
            dataGridMeta.setDataLines(dynamicValueList);
            StepMeta stepMeta = new StepMeta(stepName, dataGridMeta);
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
