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
import org.pentaho.di.core.row.value.ValueMetaString;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.getvariable.GetVariableMeta;
import org.springframework.util.ObjectUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class GetVariableStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "GetVariableMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "GetVariableMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            GetVariableMeta getVariableMeta = new GetVariableMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            List<GetVariableMeta.FieldDefinition> fieldDefinitions = new ArrayList<>(0);
            List<Map<String, Object>> fieldMappingData = getListValue(formAttributes, "parameters");
            for (Map<String, Object> fieldMapping : fieldMappingData) {
                GetVariableMeta.FieldDefinition fieldDefinition = new GetVariableMeta.FieldDefinition();
                fieldDefinition.setFieldName((String) fieldMapping.get("field"));
                fieldDefinition.setVariableString((String) fieldMapping.get("variable"));
                fieldDefinition.setCurrency((String) fieldMapping.get("currency"));
                fieldDefinition.setFieldFormat((String) fieldMapping.get("formatValue"));
                fieldDefinition.setDecimal((String) fieldMapping.get("decimal"));
                fieldDefinition.setGroup((String) fieldMapping.get("groupBy"));
                fieldDefinition.setTrimType(ValueMetaString.getTrimTypeByCode((String) fieldMapping.get("emptyValue")));
                if (!ObjectUtils.isEmpty(fieldMapping.get("lengthValue"))) {
                    fieldDefinition.setFieldLength(getIntValue(fieldMapping, "lengthValue"));
                } else {
                    fieldDefinition.setFieldLength(-1);
                }
                if (!ObjectUtils.isEmpty(fieldMapping.get("accuracy"))) {
                    fieldDefinition.setFieldPrecision(getIntValue(fieldMapping, "accuracy"));
                } else {
                    fieldDefinition.setFieldPrecision(-1);
                }
                fieldDefinition.setFieldType(ValueMetaFactory.getIdForValueMeta((String) fieldMapping.get("category")));
                fieldDefinitions.add(fieldDefinition);
            }
            getVariableMeta.setFieldDefinitions(fieldDefinitions.toArray(new GetVariableMeta.FieldDefinition[0]));
            String stepName = (String) formAttributes.get("name");
            StepMeta stepMeta = new StepMeta(stepName, getVariableMeta);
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
