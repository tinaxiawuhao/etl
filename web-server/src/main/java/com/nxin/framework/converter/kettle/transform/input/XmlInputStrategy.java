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
import org.pentaho.di.trans.steps.csvinput.CsvInputMeta;
import org.pentaho.di.trans.steps.textfileinput.TextFileInputField;
import org.pentaho.di.trans.steps.xmlinputstream.XMLInputStreamMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class XmlInputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "XmlInputMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "XmlInputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            XMLInputStreamMeta xmlInputStreamMeta = new XMLInputStreamMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName =  getStringValue(formAttributes, "name");
            String filename =  getStringValue(formAttributes, "filename");
            String downloadDir =  getStringValue(formAttributes, "downloadDir");
            String defaultStringLen = getStringValue(formAttributes, "defaultStringLen");
            String rowLimit =  getStringValue(formAttributes, "rowLimit");
            Boolean enableNamespaces = getBoolValue(formAttributes, "enableNamespaces");
            Boolean enableTrim = getBoolValue(formAttributes, "enableTrim");
            String nrRowsToSkip =  getStringValue(formAttributes, "nrRowsToSkip");
            String xmlFileName =  getStringValue(formAttributes, "xmlFileName");
            String xmlRowNumber =  getStringValue(formAttributes, "xmlRowNumber");
            String xmlDataTypeNumeric =  getStringValue(formAttributes, "xmlDataTypeNumeric");
            String xmlDataTypeDescription =  getStringValue(formAttributes, "xmlDataTypeDescription");
            String xmlLocationLine =  getStringValue(formAttributes, "xmlLocationLine");
            String xmlLocationColumn =  getStringValue(formAttributes, "xmlLocationColumn");
            String xmlElementId =  getStringValue(formAttributes, "xmlElementId");
            String xmlParentElementId =  getStringValue(formAttributes, "xmlParentElementId");
            String xmlElementLevel =  getStringValue(formAttributes, "xmlElementLevel");
            String xmlPath =  getStringValue(formAttributes, "xmlPath");
            String xmlParentPath =  getStringValue(formAttributes, "xmlParentPath");
            String xmlDataName =  getStringValue(formAttributes, "xmlDataName");
            String xmlDataValue =  getStringValue(formAttributes, "xmlDataValue");
            String encoding =  getStringValue(formAttributes, "encoding");
            xmlInputStreamMeta.setFilename(downloadDir+"\\"+filename);
            xmlInputStreamMeta.setRowLimit(rowLimit);
            xmlInputStreamMeta.setEnableTrim(enableTrim);
            xmlInputStreamMeta.setEnableNamespaces(enableNamespaces);
            xmlInputStreamMeta.setNrRowsToSkip(nrRowsToSkip);
            xmlInputStreamMeta.setDefaultStringLen(defaultStringLen);
            xmlInputStreamMeta.setFilenameField(xmlFileName);
            xmlInputStreamMeta.setRowNumberField(xmlRowNumber);
            xmlInputStreamMeta.setXmlDataTypeNumericField(xmlDataTypeNumeric);
            xmlInputStreamMeta.setXmlDataTypeDescriptionField(xmlDataTypeDescription);
            xmlInputStreamMeta.setXmlLocationLineField(xmlLocationLine);
            xmlInputStreamMeta.setXmlLocationColumnField(xmlLocationColumn);
            xmlInputStreamMeta.setXmlElementIDField(xmlElementId);
            xmlInputStreamMeta.setXmlParentElementIDField(xmlParentElementId);
            xmlInputStreamMeta.setXmlElementLevelField(xmlElementLevel);
            xmlInputStreamMeta.setXmlPathField(xmlPath);
            xmlInputStreamMeta.setXmlParentPathField(xmlParentPath);
            xmlInputStreamMeta.setXmlDataNameField(xmlDataName);
            xmlInputStreamMeta.setXmlDataValueField(xmlDataValue);
            xmlInputStreamMeta.setIncludeFilenameField(Boolean.TRUE);
            xmlInputStreamMeta.setIncludeRowNumberField(Boolean.TRUE);
            xmlInputStreamMeta.setIncludeXmlDataTypeNumericField(Boolean.TRUE);
            xmlInputStreamMeta.setIncludeXmlDataTypeDescriptionField(Boolean.TRUE);
            xmlInputStreamMeta.setIncludeXmlLocationLineField(Boolean.TRUE);
            xmlInputStreamMeta.setIncludeXmlLocationColumnField(Boolean.TRUE);
            xmlInputStreamMeta.setIncludeXmlElementIDField(Boolean.TRUE);
            xmlInputStreamMeta.setIncludeXmlParentElementIDField(Boolean.TRUE);
            xmlInputStreamMeta.setIncludeXmlElementLevelField(Boolean.TRUE);
            xmlInputStreamMeta.setIncludeXmlPathField(Boolean.TRUE);
            xmlInputStreamMeta.setIncludeXmlParentPathField(Boolean.TRUE);
            xmlInputStreamMeta.setIncludeXmlDataNameField(Boolean.TRUE);
            xmlInputStreamMeta.setIncludeXmlDataValueField(Boolean.TRUE);
            xmlInputStreamMeta.setEncoding(encoding);

            StepMeta stepMeta = new StepMeta(stepName, xmlInputStreamMeta);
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
