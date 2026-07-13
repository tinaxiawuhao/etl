package com.nxin.framework.converter.kettle.transform.process;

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
import org.pentaho.di.trans.steps.writetolog.WriteToLogMeta;
import org.springframework.util.ObjectUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class WriteToLogStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "WriteToLogMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "WriteToLogMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            WriteToLogMeta writeToLogMeta = new WriteToLogMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            List<String> fields = new ArrayList<>(0);
            String stepName = (String) formAttributes.get("name");
            int level = getIntValue(formAttributes, "level");
            String logs = (String) formAttributes.get("logs");
            boolean printHeader = getBoolValue(formAttributes, "printHeader");
            boolean useLimitRows = getBoolValue(formAttributes, "useLimitRows");
            int limitRows;
            if (ObjectUtils.isEmpty(formAttributes.get("limitRows"))) {
                limitRows = 0;
            } else {
                limitRows = getIntValue(formAttributes, "limitRows");
            }
            writeToLogMeta.setDisplayHeader(printHeader);
            writeToLogMeta.setLogLevel(level);
            writeToLogMeta.setLogMessage(logs);
            writeToLogMeta.setLimitRows(useLimitRows);
            writeToLogMeta.setLimitRowsNumber(limitRows);
            List<Map<String, String>> parameters = getListValue(formAttributes, "parameters");
            for (Map<String, String> fieldMapping : parameters) {
                fields.add(fieldMapping.get("field"));
            }
            writeToLogMeta.setFieldName(fields.toArray(new String[0]));
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            StepMeta stepMeta = new StepMeta(stepName, writeToLogMeta);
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
