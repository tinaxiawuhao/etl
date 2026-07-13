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
import org.pentaho.di.trans.steps.excelinput.ExcelInputField;
import org.pentaho.di.trans.steps.excelinput.ExcelInputMeta;
import org.pentaho.di.trans.steps.excelinput.SpreadSheetType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class ExcelInputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "ExcelInputMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "ExcelInputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            ExcelInputMeta excelInputMeta = new ExcelInputMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            String spreadSheetType = (String) formAttributes.get("spreadSheetType");
            String downloadDir = (String) formAttributes.get("downloadDir");
            String filename = (String) formAttributes.get("filename");
            String wildcard = (String) formAttributes.get("wildcard");
            boolean header = getBoolValue(formAttributes, "header");
            boolean noEmpty = getBoolValue(formAttributes, "noEmpty");
            boolean stopOnEmpty = getBoolValue(formAttributes, "stopOnEmpty");
            String limit = (String) formAttributes.get("limit");
            String encoding = (String) formAttributes.get("encoding");
            List<Map<String, String>> sheetInfoData = getListValue(formAttributes, "sheetInfos");
            List<Map<String, Object>> fieldMappingData = getListValue(formAttributes, "parameters");

            excelInputMeta.setSpreadSheetType(SpreadSheetType.valueOf(spreadSheetType));
            excelInputMeta.setFileName(new String[]{downloadDir.concat(Constant.FILE_SEPARATOR).concat(filename)});
            excelInputMeta.setFileMask(new String[]{wildcard});
            excelInputMeta.setExcludeFileMask(new String[]{null});
            excelInputMeta.setFileRequired(new String[]{"Y"});
            excelInputMeta.setIncludeSubFolders(new String[]{null});
            excelInputMeta.setStartsWithHeader(header);
            excelInputMeta.setIgnoreEmptyRows(noEmpty);
            excelInputMeta.setStopOnEmpty(stopOnEmpty);
            excelInputMeta.setRowLimit(Const.toLong(limit, 0));
            excelInputMeta.setEncoding(encoding);
            List<String> sheetNames = new ArrayList<>();
            List<Integer> startRows = new ArrayList<>();
            List<Integer> startColumns = new ArrayList<>();
            for (Map<String, String> sheetInfo : sheetInfoData) {
                sheetNames.add(sheetInfo.get("sheetName"));
                startRows.add(Const.toInt(sheetInfo.get("startRow"), 0));
                startColumns.add(Const.toInt(sheetInfo.get("startColumn"), 0));
            }
            excelInputMeta.setSheetName(sheetNames.toArray(new String[0]));
            excelInputMeta.setStartRow(startRows.stream().mapToInt(Integer::intValue).toArray());
            excelInputMeta.setStartColumn(startColumns.stream().mapToInt(Integer::intValue).toArray());

            List<ExcelInputField> excelInputFields = new ArrayList<>();
            for (Map<String, Object> fieldMapping : fieldMappingData) {
                ExcelInputField excelInputField = new ExcelInputField();
                excelInputField.setName((String) fieldMapping.get("field"));
                excelInputField.setType(ValueMetaFactory.getIdForValueMeta((String) fieldMapping.get("category")));
                excelInputField.setFormat((String) fieldMapping.get("formatValue"));
                excelInputField.setLength(getIntValue(fieldMapping, "lengthValue"));
                excelInputField.setPrecision(getIntValue(fieldMapping, "accuracy"));
                excelInputField.setCurrencySymbol(String.valueOf(fieldMapping.get("accuracy")));
                excelInputField.setDecimalSymbol(String.valueOf(fieldMapping.get("decimal")));
                excelInputField.setGroupSymbol((String) fieldMapping.get("groupBy"));
                excelInputField.setTrimType(ValueMetaString.getTrimTypeByDesc((String) fieldMapping.get("trimType")));
                excelInputField.setRepeated(Boolean.parseBoolean((String) fieldMapping.get("repeated")));
                excelInputFields.add(excelInputField);
            }
            excelInputMeta.setField(excelInputFields.toArray(new ExcelInputField[0]));
            StepMeta stepMeta = new StepMeta(stepName, excelInputMeta);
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
