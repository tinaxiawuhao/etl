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
import org.pentaho.di.trans.steps.formula.FormulaMeta;
import org.pentaho.di.trans.steps.formula.FormulaMetaFunction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class FormulaStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "FormulaMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "FormulaMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            FormulaMeta meta = new FormulaMeta();
            String stepName = (String) formAttributes.get("name");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL, 1);

            List<FormulaMetaFunction> formulas = new ArrayList<>();
            List<Map<String, Object>> formulaList = getListValue(formAttributes, "formulas");
            for (Map<String, Object> fm : formulaList) {
                String fieldName = (String) fm.get("fieldName");
                String formula = (String) fm.get("formula");
                String valueType = (String) fm.get("valueType");
                int length = getIntValue(fm, "valueLength", -1);
                int precision = getIntValue(fm, "valuePrecision", -1);
                FormulaMetaFunction func = new FormulaMetaFunction(fieldName, formula, ValueMetaFactory.getIdForValueMeta(valueType), length, precision, "");
                formulas.add(func);
            }
            meta.setFormula(formulas.toArray(new FormulaMetaFunction[0]));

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
