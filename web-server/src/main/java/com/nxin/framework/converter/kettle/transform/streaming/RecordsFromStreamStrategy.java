package com.nxin.framework.converter.kettle.transform.streaming;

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
import org.pentaho.di.trans.steps.recordsfromstream.RecordsFromStreamMeta;
import org.springframework.util.ObjectUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class RecordsFromStreamStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "RecordsFromStreamMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "RecordsFromStreamMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            RecordsFromStreamMeta recordsFromStreamMeta = new RecordsFromStreamMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            List<String> fieldList = new ArrayList<>(0);
            List<Integer> categoryList = new ArrayList<>(0);
            List<Integer> lengthList = new ArrayList<>(0);
            List<Integer> accuracyList = new ArrayList<>(0);
            List<Map<String, Object>> parameters = getListValue(formAttributes, "parameters");
            for (Map<String, Object> parameter : parameters) {
                fieldList.add((String) parameter.get("field"));
                categoryList.add(ValueMetaFactory.getIdForValueMeta((String) parameter.get("category")));
                if (!ObjectUtils.isEmpty(parameter.get("lengthValue"))) {
                    lengthList.add((int) parameter.get("lengthValue"));
                } else {
                    lengthList.add(-1);
                }
                if (!ObjectUtils.isEmpty(parameter.get("accuracy"))) {
                    accuracyList.add((int) parameter.get("accuracy"));
                } else {
                    accuracyList.add(-1);
                }
            }
            recordsFromStreamMeta.setFieldname(fieldList.toArray(new String[0]));
            recordsFromStreamMeta.setLength(lengthList.stream().mapToInt(Integer::valueOf).toArray());
            recordsFromStreamMeta.setType(categoryList.stream().mapToInt(Integer::valueOf).toArray());
            recordsFromStreamMeta.setPrecision(accuracyList.stream().mapToInt(Integer::valueOf).toArray());
            StepMeta stepMeta = new StepMeta(stepName, recordsFromStreamMeta);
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
