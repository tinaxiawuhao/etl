package com.nxin.framework.converter.kettle.transform.connect;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.mxgraph.model.mxICell;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.converter.kettle.transform.TransformConvertStrategyFactory;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.multimerge.MultiMergeJoinMeta;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class MultiMergeJoinStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "MultiMergeJoinMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "MultiMergeJoinMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            MultiMergeJoinMeta multiMergeJoinMeta = new MultiMergeJoinMeta();
            String stepName = (String) formAttributes.get("name");
            String joinType = (String) formAttributes.get("joinType");
            Map<String, Object> inputStep = (Map<String, Object>) formAttributes.get("inputStep");
            Map<String, Object> inputStepLabel = (Map<String, Object>) formAttributes.get("inputStepLabel");
            Map<String, Object> joinKey = (Map<String, Object>) formAttributes.get("joinKey");
            if (inputStep == null) {
                inputStep = Collections.emptyMap();
            }
            if (inputStepLabel == null) {
                inputStepLabel = Collections.emptyMap();
            }
            if (joinKey == null) {
                joinKey = Collections.emptyMap();
            }
            String[] steps = new String[inputStepLabel.size()];
            String[] keys = new String[joinKey.size()];
            int i = 0;
            for (Map.Entry<String, Object> entry : inputStep.entrySet()) {
                steps[i] = (String) inputStepLabel.get(entry.getKey());
                if (joinKey.get(entry.getKey()) instanceof String) {
                    keys[i] = (String) joinKey.get(entry.getKey());
                } else {
                    List<String> multiKeys = (List<String>) joinKey.get(entry.getKey());
                    keys[i] = String.join(",", multiKeys);
                }
                i++;
            }
            multiMergeJoinMeta.setJoinType(joinType);
            multiMergeJoinMeta.setInputSteps(steps);
            multiMergeJoinMeta.setKeyFields(keys);

            Map<String, Object> callbackData = new HashMap<>();
            callbackData.put("stepMetaInterface", multiMergeJoinMeta);
            getCallbackMap().put(stepName, callbackData);
            TransformConvertStrategyFactory.addCallbackStrategy(this);

            StepMeta stepMeta = new StepMeta(stepName, multiMergeJoinMeta);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            mxGeometry geometry = cell.getGeometry();
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);
            stepMeta.setCopies(1);
            return new ResponseMeta(cell.getId(), stepMeta, null, null);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {
        Iterator<Map.Entry<String, Object>> iterator = getCallbackMap().entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Object> entry = iterator.next();
            Map<String, Object> callbackData = (Map<String, Object>) entry.getValue();
            if (callbackData.get("stepMetaInterface") instanceof MultiMergeJoinMeta) {
                MultiMergeJoinMeta multiMergeJoinMeta = (MultiMergeJoinMeta) callbackData.get("stepMetaInterface");
                multiMergeJoinMeta.searchInfoAndTargetSteps(transMeta.getSteps());
                iterator.remove();
            }
        }
    }
}
