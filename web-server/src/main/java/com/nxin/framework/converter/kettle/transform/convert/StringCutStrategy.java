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
import org.pentaho.di.trans.steps.stringcut.StringCutMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class StringCutStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "StringCutMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "StringCutMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            StringCutMeta stringCutMeta = new StringCutMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            List<String> sourceList = new ArrayList<>(0);
            List<String> targetList = new ArrayList<>(0);
            List<String> fromList = new ArrayList<>(0);
            List<String> endList = new ArrayList<>(0);
            List<Map<String, String>> fieldMappingData = getListValue(formAttributes, "parameters");
            for (Map<String, String> fieldMapping : fieldMappingData) {
                sourceList.add(fieldMapping.get("source"));
                targetList.add(fieldMapping.get("target"));
                fromList.add(fieldMapping.get("from"));
                endList.add(fieldMapping.get("end"));
            }
            stringCutMeta.setFieldInStream(sourceList.toArray(new String[0]));
            stringCutMeta.setFieldOutStream(targetList.toArray(new String[0]));
            stringCutMeta.setCutFrom(fromList.toArray(new String[0]));
            stringCutMeta.setCutTo(endList.toArray(new String[0]));
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            StepMeta stepMeta = new StepMeta(stepName, stringCutMeta);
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
