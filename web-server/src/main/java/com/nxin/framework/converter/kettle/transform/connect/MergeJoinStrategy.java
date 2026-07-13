package com.nxin.framework.converter.kettle.transform.connect;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.converter.kettle.transform.TransformConvertStrategyFactory;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepIOMeta;
import org.pentaho.di.trans.step.StepIOMetaInterface;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.errorhandling.Stream;
import org.pentaho.di.trans.step.errorhandling.StreamInterface;
import org.pentaho.di.trans.steps.mergejoin.MergeJoinMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class MergeJoinStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "MergeJoinMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "MergeJoinMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            MergeJoinMeta mergeJoinMeta = new MergeJoinMeta();
            mergeJoinMeta.setDefault();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            String mergeType = (String) formAttributes.get("joinType");
            String step1 = (String) formAttributes.get("step1");
            String step2 = (String) formAttributes.get("step2");
            List<Map<String, Object>> fieldMappingData = getListValue(formAttributes, "fieldMappingData");
            List<String> keyFields1 = new ArrayList<>();
            List<String> keyFields2 = new ArrayList<>();
            fieldMappingData.forEach(item -> {
                for (String s : item.keySet()) {
                    if (s.equalsIgnoreCase("target")) {
                        keyFields1.add(item.get(s).toString());
                    }
                    if (s.equalsIgnoreCase("source")) {
                        keyFields2.add(item.get(s).toString());
                    }
                }
            });

            mergeJoinMeta.setJoinType(mergeType);
            mergeJoinMeta.setKeyFields1(keyFields1.toArray(new String[0]));
            mergeJoinMeta.setKeyFields2(keyFields2.toArray(new String[0]));


            Map<String, Object> mergeJointMetaMap = new HashMap<>(0);
            mergeJointMetaMap.put("stepMetaInterface",mergeJoinMeta);
            mergeJointMetaMap.put("step1", step1);
            mergeJointMetaMap.put("step2", step2);
            getCallbackMap().put(stepName,mergeJointMetaMap);

            TransformConvertStrategyFactory.addCallbackStrategy(this);

            StepMeta stepMeta = new StepMeta(stepName, mergeJoinMeta);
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
        Iterator<Map.Entry<String, Object>> iterator = getCallbackMap().entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Object> entry = iterator.next();
            Map<String, Object> mergeJointMetaMap = (Map<String, Object>) entry.getValue();
            if (mergeJointMetaMap.get("stepMetaInterface") instanceof MergeJoinMeta) {
                MergeJoinMeta mergeJoinMeta = (MergeJoinMeta) mergeJointMetaMap.get("stepMetaInterface");
                String step1Name = idNameMapping.get((String) mergeJointMetaMap.get("step1"));
                String step2Name = idNameMapping.get((String) mergeJointMetaMap.get("step2"));

                StepIOMetaInterface stepIOMeta = new StepIOMeta( true, true, false, false, false, false );
                List<StreamInterface> infoStreams = mergeJoinMeta.getStepIOMeta().getInfoStreams();
                infoStreams.get(0).setSubject(step1Name);
                infoStreams.get(1).setSubject(step2Name);
                for ( StreamInterface infoStream : infoStreams ) {
                    stepIOMeta.addStream( new Stream( infoStream ) );
                }
                mergeJoinMeta.setStepIOMeta(stepIOMeta);
                mergeJoinMeta.searchInfoAndTargetSteps(transMeta.getSteps());
                iterator.remove();
            }
        }
    }
}
