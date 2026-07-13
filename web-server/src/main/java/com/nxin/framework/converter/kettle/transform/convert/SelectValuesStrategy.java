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
import org.pentaho.di.core.row.value.ValueMetaBase;
import org.pentaho.di.core.row.value.ValueMetaFactory;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.selectvalues.SelectMetadataChange;
import org.pentaho.di.trans.steps.selectvalues.SelectValuesMeta;
import org.springframework.util.ObjectUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class SelectValuesStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "SelectValuesMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "SelectValuesMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            SelectValuesMeta selectValuesMeta = new SelectValuesMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            Boolean sortByName = getBoolValue(formAttributes, "sortByName");
            List<String> removeSourceList = new ArrayList<>(0);
            List<Map<String, Object>> selects = getListValue(formAttributes, "selects");
            List<SelectValuesMeta.SelectField> selectFieldList = new ArrayList<>(0);
            for (Map<String, Object> fieldMapping : selects) {
                SelectValuesMeta.SelectField selectField = new SelectValuesMeta.SelectField();
                selectField.setName((String) fieldMapping.get("source"));
                selectField.setRename((String) fieldMapping.get("target"));
                if (!ObjectUtils.isEmpty(fieldMapping.get("lengthValue"))) {
                    selectField.setLength(getIntValue(fieldMapping, "lengthValue"));
                } else {
                    selectField.setLength(-1);
                }
                if (!ObjectUtils.isEmpty(fieldMapping.get("accuracy"))) {
                    selectField.setPrecision(getIntValue(fieldMapping, "accuracy"));
                } else {
                    selectField.setPrecision(-1);
                }
                selectFieldList.add(selectField);
            }
            List<Map<String, Object>> removes = getListValue(formAttributes, "removes");
            for (Map<String, Object> fieldMapping : removes) {
                removeSourceList.add((String) fieldMapping.get("source"));
            }
            List<Map<String, Object>> metaDataList = getListValue(formAttributes, "metaData");
            List<SelectMetadataChange> selectMetadataChangeList = new ArrayList<>(0);
            for (Map<String, Object> fieldMapping : metaDataList) {
                SelectMetadataChange selectMetadataChange = new SelectMetadataChange(selectValuesMeta);
                selectMetadataChange.setName((String) fieldMapping.get("source"));
                selectMetadataChange.setRename((String) fieldMapping.get("target"));
                selectMetadataChange.setType(ValueMetaFactory.getIdForValueMeta((String) fieldMapping.get("category")));
                if (!ObjectUtils.isEmpty(fieldMapping.get("lengthValue"))) {
                    selectMetadataChange.setLength(getIntValue(fieldMapping, "lengthValue"));
                } else {
                    selectMetadataChange.setLength(-1);
                }
                if (!ObjectUtils.isEmpty(fieldMapping.get("accuracy"))) {
                    selectMetadataChange.setPrecision(getIntValue(fieldMapping, "accuracy"));
                } else {
                    selectMetadataChange.setPrecision(-1);
                }
                selectMetadataChange.setStorageType(ValueMetaBase.getStorageType((String) fieldMapping.get("binary")));
                selectMetadataChange.setConversionMask((String) fieldMapping.get("formatValue"));
                if ("Y".equals(fieldMapping.get("dateFormatLenient"))) {
                    selectMetadataChange.setDateFormatLenient(true);
                } else {
                    selectMetadataChange.setDateFormatLenient(false);
                }
                selectMetadataChange.setDateFormatLocale((String) fieldMapping.get("locale"));
                selectMetadataChange.setDateFormatTimeZone((String) fieldMapping.get("timezone"));
                if ("Y".equals(fieldMapping.get("lenientNumberConversion"))) {
                    selectMetadataChange.setLenientStringToNumber(true);
                } else {
                    selectMetadataChange.setLenientStringToNumber(false);
                }
                selectMetadataChange.setEncoding((String) fieldMapping.get("encoding"));
                selectMetadataChange.setDecimalSymbol((String) fieldMapping.get("decimal"));
                selectMetadataChange.setGroupingSymbol((String) fieldMapping.get("groupBy"));
                selectMetadataChange.setCurrencySymbol((String) fieldMapping.get("currency"));
                selectMetadataChangeList.add(selectMetadataChange);
            }
            selectValuesMeta.setSelectingAndSortingUnspecifiedFields(sortByName);
            selectValuesMeta.setSelectFields(selectFieldList.toArray(new SelectValuesMeta.SelectField[0]));
            selectValuesMeta.setDeleteName(removeSourceList.toArray(new String[0]));
            selectValuesMeta.setMeta(selectMetadataChangeList.toArray(new SelectMetadataChange[0]));
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            StepMeta stepMeta = new StepMeta(stepName, selectValuesMeta);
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
