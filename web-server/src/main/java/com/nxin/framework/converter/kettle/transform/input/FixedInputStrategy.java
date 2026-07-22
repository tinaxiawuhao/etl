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
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.fixedinput.FixedInputMeta;
import org.pentaho.di.trans.steps.fixedinput.FixedFileInputField;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class FixedInputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "FixedInputMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "FixedInputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            FixedInputMeta meta = new FixedInputMeta();
            String stepName = (String) formAttributes.get("name");
            String filename = getStringValue(formAttributes, "filename");
            String downloadDir = getStringValue(formAttributes, "downloadDir");
            String bufferSize = getStringValue(formAttributes, "bufferSize", "5000");
            boolean lazyConversion = getBoolValue(formAttributes, "lazyConversion", true);
            boolean headerPresent = getBoolValue(formAttributes, "headerPresent", false);
            String lineWidth = getStringValue(formAttributes, "lineWidth");
            boolean lineFeedPresent = getBoolValue(formAttributes, "lineFeedPresent", true);
            boolean runningInParallel = getBoolValue(formAttributes, "runningInParallel", false);
            String fileType = getStringValue(formAttributes, "fileType", "mixed");
            String encoding = getStringValue(formAttributes, "encoding", "UTF-8");

            String filePath = (downloadDir != null && !downloadDir.isEmpty() ? downloadDir + Constant.FILE_SEPARATOR : "") + filename;
            meta.setFilename(filePath);
            meta.setBufferSize(bufferSize);
            meta.setLazyConversionActive(lazyConversion);
            meta.setHeaderPresent(headerPresent);
            meta.setLineWidth(lineWidth);
            meta.setLineFeedPresent(lineFeedPresent);
            meta.setRunningInParallel(runningInParallel);
            meta.setEncoding(encoding);
            if ("dos".equalsIgnoreCase(fileType)) {
                meta.setFileType(FixedInputMeta.FILE_TYPE_DOS);
            } else if ("unix".equalsIgnoreCase(fileType)) {
                meta.setFileType(FixedInputMeta.FILE_TYPE_UNIX);
            } else {
                meta.setFileType(FixedInputMeta.FILE_TYPE_NONE);
            }

            List<Map<String, String>> fieldMappingData = getListValue(formAttributes, "parameters");
            List<FixedFileInputField> fields = new ArrayList<>();
            for (Map<String, String> fm : fieldMappingData) {
                FixedFileInputField field = new FixedFileInputField();
                field.setName(fm.get("field"));
                field.setType(ValueMetaFactory.getIdForValueMeta(fm.get("category")));
                field.setFormat(fm.get("formatValue"));
                field.setLength(Const.toInt(fm.get("lengthValue"), -1));
                field.setPrecision(Const.toInt(fm.get("accuracy"), -1));
                field.setCurrency(fm.get("accuracy"));
                field.setDecimal(fm.get("decimal"));
                field.setGrouping(fm.get("groupBy"));
                field.setWidth(Const.toInt(fm.get("width"), -1));
                fields.add(field);
            }
            meta.setFieldDefinition(fields.toArray(new FixedFileInputField[0]));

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
}
