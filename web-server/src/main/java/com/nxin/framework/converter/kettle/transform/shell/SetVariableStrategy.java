package com.nxin.framework.converter.kettle.transform.shell;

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
import org.pentaho.di.trans.steps.setvariable.SetVariableMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class SetVariableStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "SetVariableMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "SetVariableMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            SetVariableMeta setVariableMeta = new SetVariableMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            List<String> fieldList = new ArrayList<>(0);
            List<String> variableList = new ArrayList<>(0);
            List<Integer> scopeList = new ArrayList<>(0);
            List<String> defaultValueList = new ArrayList<>(0);
            List<Map<String, String>> fieldMappingData = getListValue(formAttributes, "parameters");
            for (Map<String, String> fieldMapping : fieldMappingData) {
                fieldList.add(fieldMapping.get("field"));
                variableList.add(fieldMapping.get("variable"));
                scopeList.add(SetVariableMeta.getVariableType(fieldMapping.get("scope")));
                defaultValueList.add(fieldMapping.get("defaultValue"));
            }
            setVariableMeta.setFieldName(fieldList.toArray(new String[0]));
            setVariableMeta.setVariableName(variableList.toArray(new String[0]));
            setVariableMeta.setVariableType(scopeList.stream().mapToInt(Integer::valueOf).toArray());
            setVariableMeta.setDefaultValue(defaultValueList.toArray(new String[0]));
            setVariableMeta.setUsingFormatting(true);
            String stepName = (String) formAttributes.get("name");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            StepMeta stepMeta = new StepMeta(stepName, setVariableMeta);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            mxGeometry geometry = cell.getGeometry();
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);
            stepMeta.setCopies(parallel);
            return new ResponseMeta(cell.getId(), stepMeta, null, null);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {

    }
}
