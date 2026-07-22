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
import org.pentaho.di.trans.steps.fuzzymatch.FuzzyMatchMeta;

import java.util.Map;

@Slf4j
@Component
public class FuzzyMatchStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "FuzzyMatchMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "FuzzyMatchMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            FuzzyMatchMeta meta = new FuzzyMatchMeta();
            String stepName = (String) formAttributes.get("name");
            String mainStreamField = getStringValue(formAttributes, "mainStreamField");
            String lookupField = getStringValue(formAttributes, "lookupField");
            String outputMatchField = getStringValue(formAttributes, "outputMatchField");
            String outputValueField = getStringValue(formAttributes, "outputValueField");
            boolean getCloserValue = getBoolValue(formAttributes, "getCloserValue", false);
            boolean caseSensitive = getBoolValue(formAttributes, "caseSensitive", false);
            String minimalValue = getStringValue(formAttributes, "minimalValue");
            String maximalValue = getStringValue(formAttributes, "maximalValue");
            String separator = getStringValue(formAttributes, "separator");
            String algorithmTypeDesc = getStringValue(formAttributes, "algorithmType", "Levenshtein");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL, 1);

            meta.setMainStreamField(mainStreamField);
            meta.setLookupField(lookupField);
            meta.setOutputMatchField(outputMatchField);
            meta.setOutputValueField(outputValueField);
            meta.setGetCloserValue(getCloserValue);
            meta.setCaseSensitive(caseSensitive);
            meta.setMinimalValue(minimalValue);
            meta.setMaximalValue(maximalValue);
            meta.setSeparator(separator);
            meta.setAlgorithmType(FuzzyMatchMeta.getAlgorithmTypeByDesc(algorithmTypeDesc));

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
