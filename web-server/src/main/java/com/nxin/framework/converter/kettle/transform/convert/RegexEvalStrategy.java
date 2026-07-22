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
import org.pentaho.di.trans.steps.regexeval.RegexEvalMeta;

import java.util.Map;

@Slf4j
@Component
public class RegexEvalStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "RegexEvalMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "RegexEvalMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            RegexEvalMeta meta = new RegexEvalMeta();
            String stepName = (String) formAttributes.get("name");
            String script = getStringValue(formAttributes, "script");
            String matcher = getStringValue(formAttributes, "matcher");
            String resultFieldName = getStringValue(formAttributes, "resultFieldName");
            boolean useVariableInterpolation = getBoolValue(formAttributes, "useVariableInterpolation", false);
            boolean allowCaptureGroups = getBoolValue(formAttributes, "allowCaptureGroups", false);
            boolean replaceFields = getBoolValue(formAttributes, "replaceFields", false);
            boolean caseInsensitive = getBoolValue(formAttributes, "caseInsensitive", false);
            boolean comment = getBoolValue(formAttributes, "comment", false);
            boolean dotAll = getBoolValue(formAttributes, "dotAll", false);
            boolean multiline = getBoolValue(formAttributes, "multiline", false);
            boolean unicode = getBoolValue(formAttributes, "unicode", false);
            boolean unixLineEndings = getBoolValue(formAttributes, "unixLineEndings", false);
            boolean canonicalEquality = getBoolValue(formAttributes, "canonicalEquality", false);
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL, 1);

            meta.setScript(script);
            meta.setMatcher(matcher);
            meta.setResultFieldName(resultFieldName);
            meta.setUseVariableInterpolationFlag(useVariableInterpolation);
            meta.setAllowCaptureGroupsFlag(allowCaptureGroups);
            meta.setReplacefields(replaceFields);
            meta.setCaseInsensitiveFlag(caseInsensitive);
            meta.setCommentFlag(comment);
            meta.setDotAllFlag(dotAll);
            meta.setMultilineFlag(multiline);
            meta.setUnicodeFlag(unicode);
            meta.setUnixLineEndingsFlag(unixLineEndings);
            meta.setCanonicalEqualityFlag(canonicalEquality);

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
