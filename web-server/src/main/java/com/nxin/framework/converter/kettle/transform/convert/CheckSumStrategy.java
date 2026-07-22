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
import org.pentaho.di.trans.steps.checksum.CheckSumMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class CheckSumStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "CheckSumMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "CheckSumMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            CheckSumMeta meta = new CheckSumMeta();
            String stepName = (String) formAttributes.get("name");
            String resultFieldName = getStringValue(formAttributes, "resultFieldName", "checksum");
            String checkSumTypeDesc = getStringValue(formAttributes, "checkSumType", "CRC32");
            String resultTypeDesc = getStringValue(formAttributes, "resultType", "String");
            String evaluationMethodDesc = getStringValue(formAttributes, "evaluationMethod", "Simple");
            String fieldSeparatorString = getStringValue(formAttributes, "fieldSeparatorString", "");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL, 1);

            meta.setResultFieldName(resultFieldName);
            meta.setCheckSumType(meta.getTypeByDesc());
            meta.setResultType(meta.getResultTypeByDesc(resultTypeDesc));
            meta.setEvaluationMethod(meta.getEvaluationMethodByDesc(evaluationMethodDesc));
            meta.setFieldSeparatorString(fieldSeparatorString);

            List<String> fieldNames = new ArrayList<>();
            List<Map<String, String>> fields = getListValue(formAttributes, "fields");
            for (Map<String, String> field : fields) {
                fieldNames.add(field.get("fieldName"));
            }
            meta.setFieldName(fieldNames.toArray(new String[0]));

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
