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
import org.pentaho.di.trans.steps.splitfieldtorows.SplitFieldToRowsMeta;

import java.util.Map;

@Slf4j
@Component
public class SplitFieldToRowsStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "SplitFieldToRowsMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "SplitFieldToRowsMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            SplitFieldToRowsMeta splitFieldToRowsMeta = new SplitFieldToRowsMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            String field = (String) formAttributes.get("field");
            String target = (String) formAttributes.get("target");
            String delimiter = (String) formAttributes.get("delimiter");
            Boolean splitByReg = getBoolValue(formAttributes, "splitByReg");
            Boolean useLineNo = getBoolValue(formAttributes, "useLineNo");
            Boolean resetLineNo = getBoolValue(formAttributes, "resetLineNo");
            String lineName = (String) formAttributes.get("lineName");
            splitFieldToRowsMeta.setSplitField(field);
            splitFieldToRowsMeta.setNewFieldname(target);
            splitFieldToRowsMeta.setDelimiter(delimiter);
            splitFieldToRowsMeta.setDelimiterRegex(splitByReg);
            splitFieldToRowsMeta.setIncludeRowNumber(useLineNo);
            splitFieldToRowsMeta.setResetRowNumber(resetLineNo);
            splitFieldToRowsMeta.setRowNumberField(lineName);
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            StepMeta stepMeta = new StepMeta(stepName, splitFieldToRowsMeta);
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
