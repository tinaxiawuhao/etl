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
import org.pentaho.di.core.Const;
import org.pentaho.di.core.row.value.ValueMetaFactory;
import org.pentaho.di.core.row.value.ValueMetaString;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.textfileinput.TextFileInputMeta;
import org.pentaho.di.trans.steps.textfileinput.TextFileInputField;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class TextFileInputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "TextFileInputMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "TextFileInputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            TextFileInputMeta meta = new TextFileInputMeta();
            String stepName = (String) formAttributes.get("name");
            String filename = getStringValue(formAttributes, "filename");
            String downloadDir = getStringValue(formAttributes, "downloadDir");
            String separator = getStringValue(formAttributes, "separator", ",");
            String enclosure = getStringValue(formAttributes, "enclosure", "\"");
            String fileFormat = getStringValue(formAttributes, "fileFormat", "mixed");
            String encoding = getStringValue(formAttributes, "encoding", "UTF-8");
            boolean headerPresent = getBoolValue(formAttributes, "headerPresent", true);
            boolean noEmptyLines = getBoolValue(formAttributes, "noEmptyLines", true);
            boolean breakInEnclosure = getBoolValue(formAttributes, "breakInEnclosureAllowed", false);
            boolean errorIgnored = getBoolValue(formAttributes, "errorIgnored", false);
            String escapeCharacter = getStringValue(formAttributes, "escapeCharacter");
            long rowLimit = getLongValue(formAttributes, "rowLimit", 0);
            String rowNumField = getStringValue(formAttributes, "rowNumField");

            String filePath = (downloadDir != null && !downloadDir.isEmpty() ? downloadDir + Constant.FILE_SEPARATOR : "") + filename;
            meta.setFileName(new String[]{filePath});
            meta.setFileMask(new String[]{""});
            meta.setSeparator(separator);
            meta.setEnclosure(enclosure);
            meta.setFileFormat(fileFormat);
            meta.setEncoding(encoding);
            meta.setHeader(headerPresent);
            meta.setNoEmptyLines(noEmptyLines);
            meta.setBreakInEnclosureAllowed(breakInEnclosure);
            meta.setErrorIgnored(errorIgnored);
            meta.setEscapeCharacter(escapeCharacter.isEmpty() ? null : escapeCharacter);
            meta.setRowLimit(rowLimit);
            if (!rowNumField.isEmpty()) {
                meta.setRowNumberField(rowNumField);
            }
            meta.setFileType("CSV");

            List<Map<String, String>> fieldMappingData = getListValue(formAttributes, "parameters");
            List<TextFileInputField> fields = new ArrayList<>();
            for (Map<String, String> fm : fieldMappingData) {
                TextFileInputField field = new TextFileInputField();
                field.setName(fm.get("field"));
                field.setType(ValueMetaFactory.getIdForValueMeta(fm.get("category")));
                field.setFormat(fm.get("formatValue"));
                field.setLength(Const.toInt(fm.get("lengthValue"), -1));
                field.setPrecision(Const.toInt(fm.get("accuracy"), -1));
                field.setCurrencySymbol(fm.get("accuracy"));
                field.setDecimalSymbol(fm.get("decimal"));
                field.setGroupSymbol(fm.get("groupBy"));
                field.setTrimType(ValueMetaString.getTrimTypeByDesc(fm.get("trimType")));
                fields.add(field);
            }
            meta.setInputFields(fields.toArray(new TextFileInputField[0]));

            StepMeta stepMeta = new StepMeta(stepName, meta);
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

    private long getLongValue(Map<String, Object> map, String key, long defaultValue) {
        Object val = map.get(key);
        if (val == null) return defaultValue;
        if (val instanceof Number) return ((Number) val).longValue();
        try { return Long.parseLong(val.toString()); } catch (NumberFormatException e) { return defaultValue; }
    }
}
