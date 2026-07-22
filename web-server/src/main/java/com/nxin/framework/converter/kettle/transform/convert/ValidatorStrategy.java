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
import org.pentaho.di.core.row.value.ValueMetaFactory;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.validator.Validation;
import org.pentaho.di.trans.steps.validator.ValidatorMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class ValidatorStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "ValidatorMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "ValidatorMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            ValidatorMeta meta = new ValidatorMeta();
            String stepName = (String) formAttributes.get("name");
            boolean validatingAll = getBoolValue(formAttributes, "validatingAll", true);
            boolean concatenatingErrors = getBoolValue(formAttributes, "concatenatingErrors", false);
            String concatenationSeparator = getStringValue(formAttributes, "concatenationSeparator", ", ");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL, 1);

            meta.setValidatingAll(validatingAll);
            meta.setConcatenatingErrors(concatenatingErrors);
            meta.setConcatenationSeparator(concatenationSeparator);

            List<Validation> validations = new ArrayList<>();
            List<Map<String, Object>> fieldRules = getListValue(formAttributes, "validations");
            for (Map<String, Object> rule : fieldRules) {
                Validation validation = new Validation();
                validation.setFieldName((String) rule.get("fieldName"));
                validation.setDataType(ValueMetaFactory.getIdForValueMeta((String) rule.get("dataType")));
                validation.setMaximumLength((String) rule.get("maximumLength"));
                validation.setMinimumLength((String) rule.get("minimumLength"));
                validation.setMinimumValue((String) rule.get("minimumValue"));
                validation.setMaximumValue((String) rule.get("maximumValue"));
                validation.setNullAllowed(getBoolValue(rule, "nullAllowed", true));
                validation.setErrorCode((String) rule.get("errorCode"));
                validation.setErrorDescription((String) rule.get("errorDescription"));
                validation.setDataTypeVerified(getBoolValue(rule, "dataTypeVerified", true));
                String allowedValuesStr = (String) rule.get("allowedValues");
                if (allowedValuesStr != null && !allowedValuesStr.isEmpty()) {
                    validation.setAllowedValues(allowedValuesStr.split(","));
                }
                validations.add(validation);
            }
            meta.setValidations(validations);

            StepMeta stepMeta = new StepMeta(stepName, meta);
            stepMeta.setCopies(parallel);
            if (formAttributes.containsKey("distribute")) {
                stepMeta.setDistributes(getBoolValue(formAttributes, "distribute"));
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
