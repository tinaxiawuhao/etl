package com.nxin.framework.converter.kettle.transform.process;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.converter.kettle.transform.TransformConvertStrategyFactory;
import com.nxin.framework.enums.Constant;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.blockuntilstepsfinish.BlockUntilStepsFinishMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class BlockUntilStepsFinishStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "BlockUntilStepsFinishMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "BlockUntilStepsFinishMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            BlockUntilStepsFinishMeta blockUntilStepsFinishMeta = new BlockUntilStepsFinishMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            List<Map<String, Object>> steps = getListValue(formAttributes, "steps");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            StepMeta stepMeta = new StepMeta(stepName, blockUntilStepsFinishMeta);
            TransformConvertStrategyFactory.addCallbackStrategy(this);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            Map<String, Object> blockUntilStepsFinishMetaMap = new HashMap<>(0);
            blockUntilStepsFinishMetaMap.put("stepMetaInterface", blockUntilStepsFinishMeta);
            blockUntilStepsFinishMetaMap.put("steps", steps);
            getCallbackMap().put(stepName, blockUntilStepsFinishMetaMap);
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
        Iterator<Map.Entry<String, Object>> iterator = getCallbackMap().entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Object> entry = iterator.next();
            Map<String, Object> blockUntilStepsFinishMetaMap = (Map<String, Object>) entry.getValue();
            if (blockUntilStepsFinishMetaMap.get("stepMetaInterface") instanceof BlockUntilStepsFinishMeta) {
                BlockUntilStepsFinishMeta blockUntilStepsFinishMeta = (BlockUntilStepsFinishMeta) blockUntilStepsFinishMetaMap.get("stepMetaInterface");
                List<Map<String, Object>> steps = (List<Map<String, Object>>) blockUntilStepsFinishMetaMap.get("steps");
                List<String> stepNameList = new ArrayList<>(0);
                List<String> stepConyNrList = new ArrayList<>(0);
                for (Map<String, Object> step : steps) {
                    stepNameList.add(idNameMapping.get(String.valueOf(step.get("step"))));
                    stepConyNrList.add(String.valueOf(step.get("copyNr")));
                }
                blockUntilStepsFinishMeta.setStepName(stepNameList.toArray(new String[0]));
                blockUntilStepsFinishMeta.setStepCopyNr(stepConyNrList.toArray(new String[0]));
                iterator.remove();
            }
        }
    }
}
