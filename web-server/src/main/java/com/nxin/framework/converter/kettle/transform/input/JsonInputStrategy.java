package com.nxin.framework.converter.kettle.transform.input;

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
import org.pentaho.di.trans.steps.jsoninput.JsonInputField;
import org.pentaho.di.trans.steps.jsoninput.JsonInputMeta;
import org.springframework.util.ObjectUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class JsonInputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "JsonInputMeta";
    }

    private static final String SOURCE_FROM_FILE = "file";

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "JsonInputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            JsonInputMeta jsonInputMeta = new JsonInputMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            String sourceFrom = (String) formAttributes.get("sourceFrom");
            String downloadDir = (String) formAttributes.get("downloadDir");
            String filename = (String) formAttributes.get("filename");
            String wildcard = (String) formAttributes.get("wildcard");
            String valueField = (String) formAttributes.get("valueField");
            boolean ignoreEmptyFile = getBoolValue(formAttributes, "ignoreEmptyFile");
            boolean notFailIfNoFile = getBoolValue(formAttributes, "notFailIfNoFile");
            boolean ignoreMissingPath = getBoolValue(formAttributes, "ignoreMissingPath");
            boolean defaultPathLeafToNull = getBoolValue(formAttributes, "defaultPathLeafToNull");
            int rowLimit = getIntValue(formAttributes, "rowLimit");
            jsonInputMeta.setFieldValue(valueField);
            jsonInputMeta.setIgnoreEmptyFile(ignoreEmptyFile);
            jsonInputMeta.setDoNotFailIfNoFile(notFailIfNoFile);
            jsonInputMeta.setIgnoreMissingPath(ignoreMissingPath);
            jsonInputMeta.setDefaultPathLeafToNull(defaultPathLeafToNull);
            jsonInputMeta.setRowLimit(rowLimit);
            if (SOURCE_FROM_FILE.equals(sourceFrom)) {
                jsonInputMeta.setInFields(false);
                jsonInputMeta.inputFiles = new JsonInputMeta.InputFiles();
                jsonInputMeta.inputFiles.allocate(1);
                jsonInputMeta.setFileName(new String[]{downloadDir.concat(Constant.FILE_SEPARATOR).concat(filename)});
                jsonInputMeta.setFileMask(new String[]{wildcard});
                jsonInputMeta.setExcludeFileMask(new String[]{null});
                jsonInputMeta.setFileRequired(new String[]{"Y"});
                jsonInputMeta.setIncludeSubFolders(new String[]{null});
            } else {
                jsonInputMeta.setInFields(true);
            }
            List<Map<String, Object>> parameters = getListValue(formAttributes, "parameters");
            List<JsonInputField> jsonInputFields = new ArrayList<>(0);
            for (Map<String, Object> fieldMapping : parameters) {
                JsonInputField jsonInputField = new JsonInputField();
                jsonInputField.setName((String) fieldMapping.get("field"));
                jsonInputField.setPath((String) fieldMapping.get("path"));
                jsonInputField.setType((String) fieldMapping.get("category"));
                jsonInputField.setFormat((String) fieldMapping.get("formatValue"));
                if (!ObjectUtils.isEmpty(fieldMapping.get("lengthValue"))) {
                    jsonInputField.setLength(getIntValue(fieldMapping, "lengthValue"));
                } else {
                    jsonInputField.setLength(-1);
                }
                if (!ObjectUtils.isEmpty(fieldMapping.get("accuracy"))) {
                    jsonInputField.setPrecision(getIntValue(fieldMapping, "accuracy"));
                } else {
                    jsonInputField.setPrecision(-1);
                }
                jsonInputField.setCurrencySymbol((String) fieldMapping.get("currency"));
                jsonInputField.setDecimalSymbol((String) fieldMapping.get("decimal"));
                jsonInputField.setGroupSymbol((String) fieldMapping.get("groupBy"));
                jsonInputField.setTrimType((String) fieldMapping.get("removeBlank"));
                if ("Y".equals(fieldMapping.get("repeat"))) {
                    jsonInputField.setRepeated(true);
                } else {
                    jsonInputField.setRepeated(false);
                }
                jsonInputFields.add(jsonInputField);
            }
            jsonInputMeta.setInputFields(jsonInputFields.toArray(new JsonInputField[0]));
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            StepMeta stepMeta = new StepMeta(stepName, jsonInputMeta);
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
