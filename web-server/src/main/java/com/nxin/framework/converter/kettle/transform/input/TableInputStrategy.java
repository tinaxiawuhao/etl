package com.nxin.framework.converter.kettle.transform.input;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.converter.kettle.transform.TransformConvertStrategyFactory;
import com.nxin.framework.entity.basic.Datasource;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.utils.DatabaseMetaUtils;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.core.encryption.Encr;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepIOMeta;
import org.pentaho.di.trans.step.StepIOMetaInterface;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.errorhandling.Stream;
import org.pentaho.di.trans.step.errorhandling.StreamInterface;
import org.pentaho.di.trans.steps.tableinput.TableInputMeta;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
public class TableInputStrategy extends AbstractTransformConvertStrategy {

    public static final String STYLE = "TableInputMeta";

    @Override
    public String getCode() {
        return STYLE;
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && STYLE.equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            int databaseId = getIntValue(formAttributes, "datasource");
            String sql = (String) formAttributes.get("sql");
            boolean lazyConversionActive = getBoolValue(formAttributes, "lazyConversionActive");
            boolean executeEachInputRow = getBoolValue(formAttributes, "executeEachInputRow");
            boolean variableReplacementActive = getBoolValue(formAttributes, "variableReplacementActive");
            String lookupFromStepValue = (String) formAttributes.get("lookupFromStepValue");
            int rowLimit = getIntValue(formAttributes, "rowLimit");
            TableInputMeta tableInputMeta = new TableInputMeta();
            tableInputMeta.setSQL(sql);
            tableInputMeta.setLazyConversionActive(lazyConversionActive);
            tableInputMeta.setExecuteEachInputRow(executeEachInputRow);
            tableInputMeta.setVariableReplacementActive(variableReplacementActive);
            tableInputMeta.setRowLimit(String.valueOf(rowLimit));
            DatabaseMeta databaseMeta = resolveDatabaseMeta(databaseId);
            if (databaseMeta != null) {
                tableInputMeta.setDatabaseMeta(databaseMeta);
            }
            if (StringUtils.hasLength(lookupFromStepValue)) {
                Map<String, Object> tableInputMetaMap = new HashMap<>(0);
                tableInputMetaMap.put("stepMetaInterface", tableInputMeta);
                tableInputMetaMap.put("previousStep", lookupFromStepValue);
                getCallbackMap().put(stepName, tableInputMetaMap);
            }
            StepMeta stepMeta = new StepMeta(stepName, tableInputMeta);
            TransformConvertStrategyFactory.addCallbackStrategy(this);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            mxGeometry geometry = cell.getGeometry();
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);
            return new ResponseMeta(cell.getId(), stepMeta, databaseMeta, null);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {
        Iterator<Map.Entry<String, Object>> iterator = getCallbackMap().entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Object> entry = iterator.next();
            Map<String, Object> tableInputMetaMap = (Map<String, Object>) entry.getValue();
            if (tableInputMetaMap.get("stepMetaInterface") instanceof TableInputMeta) {
                TableInputMeta tableInputMeta = (TableInputMeta) tableInputMetaMap.get("stepMetaInterface");
                String previousStep = idNameMapping.get((String) tableInputMetaMap.get("previousStep"));
                StepIOMetaInterface stepIOMeta = new StepIOMeta(true, true, false, false, false, false);
                List<StreamInterface> infoStreams = tableInputMeta.getStepIOMeta().getInfoStreams();
                infoStreams.get(0).setSubject(previousStep);
                stepIOMeta.addStream(new Stream(infoStreams.get(0)));
                tableInputMeta.setStepIOMeta(stepIOMeta);
                tableInputMeta.searchInfoAndTargetSteps(transMeta.getSteps());
                iterator.remove();
            }
        }
    }
}
