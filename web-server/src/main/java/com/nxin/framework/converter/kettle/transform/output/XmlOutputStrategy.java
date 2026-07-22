package com.nxin.framework.converter.kettle.transform.output;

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
import org.pentaho.di.trans.steps.xmloutput.XMLOutputMeta;
import org.pentaho.di.trans.steps.xmloutput.XMLField;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Component
public class XmlOutputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "XMLOutputMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "XMLOutputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            XMLOutputMeta meta = new XMLOutputMeta();
            String stepName = (String) formAttributes.get("name");
            String filename = getStringValue(formAttributes, "filename");
            String suffix = getStringValue(formAttributes, "suffix", "xml");
            String encoding = getStringValue(formAttributes, "encoding", "UTF-8");
            String mainElement = getStringValue(formAttributes, "mainElement", "rows");
            String repeatElement = getStringValue(formAttributes, "repeatElement", "row");
            String nameSpace = getStringValue(formAttributes, "nameSpace");
            boolean zipped = getBoolValue(formAttributes, "zipped", false);
            boolean append = getBoolValue(formAttributes, "append", false);
            boolean doNotOpenNewFileInit = getBoolValue(formAttributes, "doNotOpenNewFileInit", false);
            boolean dateInFilename = getBoolValue(formAttributes, "dateInFilename", false);
            boolean timeInFilename = getBoolValue(formAttributes, "timeInFilename", false);
            int splitEvery = getIntValue(formAttributes, "splitEvery", 0);
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL, 1);

            org.pentaho.di.core.variables.VariableSpace variableSpace = transMeta;
            String filePath = filename;
            meta.setFileName(filePath);
            meta.setExtension(suffix);
            meta.setEncoding(encoding);
            meta.setMainElement(mainElement);
            meta.setRepeatElement(repeatElement);
            meta.setNameSpace(nameSpace);
            meta.setZipped(zipped);
            meta.setDoNotOpenNewFileInit(doNotOpenNewFileInit);
            meta.setDateInFilename(dateInFilename);
            meta.setTimeInFilename(timeInFilename);
            meta.setSplitEvery(splitEvery);

            List<Map<String, String>> parameters = getListValue(formAttributes, "parameters");
            List<XMLField> outputFields = new ArrayList<>();
            for (Map<String, String> param : parameters) {
                XMLField field = new XMLField();
                field.setFieldName(param.get("field"));
                field.setElementName(param.get("element"));
                outputFields.add(field);
            }
            meta.setOutputFields(outputFields.toArray(new XMLField[0]));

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
