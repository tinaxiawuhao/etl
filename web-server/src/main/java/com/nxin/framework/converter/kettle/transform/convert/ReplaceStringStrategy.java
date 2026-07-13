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
import com.nxin.framework.utils.BooleanUtils;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.replacestring.ReplaceStringMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class ReplaceStringStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "ReplaceStringMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "ReplaceStringMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            ReplaceStringMeta replaceStringMeta = new ReplaceStringMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            List<String> sourceList = new ArrayList<>(0);
            List<String> targetList = new ArrayList<>(0);
            List<Boolean> useRegList = new ArrayList<>(0);
            List<String> searchList = new ArrayList<>(0);
            List<String> replaceList = new ArrayList<>(0);
            List<Boolean> emptyValueList = new ArrayList<>(0);
            List<String> replaceWithFieldList = new ArrayList<>(0);
            List<Boolean> matchList = new ArrayList<>(0);
            List<Boolean> ignoreList = new ArrayList<>(0);
            List<Boolean> unicodeList = new ArrayList<>(0);
            List<Map<String, Object>> fieldMappingData = getListValue(formAttributes, "parameters");
            for (Map<String, Object> fieldMapping : fieldMappingData) {
                sourceList.add((String) fieldMapping.get("source"));
                targetList.add((String) fieldMapping.get("target"));
                if ("Y".equals(fieldMapping.get("useReg"))) {
                    useRegList.add(true);
                } else {
                    useRegList.add(false);
                }
                searchList.add((String) fieldMapping.get("search"));
                replaceList.add((String) fieldMapping.get("replace"));
                if ("Y".equals(fieldMapping.get("emptyValue"))) {
                    emptyValueList.add(true);
                } else {
                    emptyValueList.add(false);
                }
                replaceWithFieldList.add((String) fieldMapping.get("replaceWithField"));
                if ("Y".equals(fieldMapping.get("match"))) {
                    matchList.add(true);
                } else {
                    matchList.add(false);
                }
                if ("Y".equals(fieldMapping.get("ignore"))) {
                    ignoreList.add(true);
                } else {
                    ignoreList.add(false);
                }
                if ("Y".equals(fieldMapping.get("unicode"))) {
                    unicodeList.add(true);
                } else {
                    unicodeList.add(false);
                }
            }
            replaceStringMeta.setFieldInStream(sourceList.toArray(new String[0]));
            replaceStringMeta.setFieldOutStream(targetList.toArray(new String[0]));
            replaceStringMeta.setUseRegEx(useRegList.stream().collect(BooleanUtils.TO_BOOLEAN_ARRAY));
            replaceStringMeta.setReplaceString(searchList.toArray(new String[0]));
            replaceStringMeta.setReplaceByString(replaceList.toArray(new String[0]));
            replaceStringMeta.setEmptyString(emptyValueList.stream().collect(BooleanUtils.TO_BOOLEAN_ARRAY));
            replaceStringMeta.setFieldReplaceByString(replaceWithFieldList.toArray(new String[0]));
            replaceStringMeta.setWholeWord(matchList.stream().collect(BooleanUtils.TO_BOOLEAN_ARRAY));
            replaceStringMeta.setCaseSensitive(ignoreList.stream().collect(BooleanUtils.TO_BOOLEAN_ARRAY));
            replaceStringMeta.setIsUnicode(unicodeList.stream().collect(BooleanUtils.TO_BOOLEAN_ARRAY));
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            StepMeta stepMeta = new StepMeta(stepName, replaceStringMeta);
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
