package com.nxin.framework.converter.kettle.transform.connect;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.TransformConvertStrategyFactory;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.errorhandling.StreamInterface;
import org.pentaho.di.trans.steps.append.AppendMeta;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;

import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Component
public class AppendStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "AppendMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (!cell.isVertex() || !"AppendMeta".equalsIgnoreCase(cell.getStyle())) {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }

        Element value = (Element) cell.getValue();
        Map<String, Object> formAttributes = objectMapper.readValue(
                value.getAttribute("form"),
                new TypeReference<>() {
                }
        );
        AppendMeta appendMeta = new AppendMeta();
        appendMeta.setDefault();
        String stepName = getStringValue(formAttributes, "name");

        getCallbackMap().put(stepName, Map.of(
                "stepMetaInterface", appendMeta,
                "headStep", getStringValue(formAttributes, "headStep"),
                "tailStep", getStringValue(formAttributes, "tailStep")
        ));
        TransformConvertStrategyFactory.addCallbackStrategy(this);

        StepMeta stepMeta = new StepMeta(stepName, appendMeta);
        if (formAttributes.containsKey("distribute")) {
            stepMeta.setDistributes(getBoolValue(formAttributes, "distribute"));
        }
        mxGeometry geometry = cell.getGeometry();
        stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
        stepMeta.setDraw(true);
        return new ResponseMeta(cell.getId(), stepMeta, null, null);
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {
        Iterator<Map.Entry<String, Object>> iterator = getCallbackMap().entrySet().iterator();
        while (iterator.hasNext()) {
            Map<String, Object> callback = (Map<String, Object>) iterator.next().getValue();
            if (!(callback.get("stepMetaInterface") instanceof AppendMeta appendMeta)) {
                continue;
            }

            String headStepName = idNameMapping.get((String) callback.get("headStep"));
            String tailStepName = idNameMapping.get((String) callback.get("tailStep"));
            List<StreamInterface> streams = appendMeta.getStepIOMeta().getInfoStreams();
            streams.get(0).setSubject(headStepName);
            streams.get(1).setSubject(tailStepName);
            appendMeta.searchInfoAndTargetSteps(transMeta.getSteps());
            iterator.remove();
        }
    }
}
