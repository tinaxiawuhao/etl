package com.nxin.framework.converter.kettle.transform.lookup;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.TransformConvertStrategyFactory;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import org.pentaho.di.core.row.value.ValueMetaFactory;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.errorhandling.StreamInterface;
import org.pentaho.di.trans.steps.streamlookup.StreamLookupMeta;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.w3c.dom.Element;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Component
public class StreamLookupStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "StreamLookupMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (!cell.isVertex() || !"StreamLookupMeta".equalsIgnoreCase(cell.getStyle())) {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }

        Element value = (Element) cell.getValue();
        Map<String, Object> formAttributes = objectMapper.readValue(
                value.getAttribute("form"),
                new TypeReference<>() {
                }
        );

        StreamLookupMeta streamLookupMeta = new StreamLookupMeta();
        streamLookupMeta.setDefault();
        String stepName = getStringValue(formAttributes, "name");
        int parallel = getIntValue(formAttributes, "parallel", 1);

        streamLookupMeta.setInputSorted(getBoolValue(formAttributes, "inputSorted"));
        streamLookupMeta.setMemoryPreservationActive(getBoolValue(formAttributes, "memoryPreservation"));
        streamLookupMeta.setUsingSortedList(getBoolValue(formAttributes, "usingSortedList"));
        streamLookupMeta.setUsingIntegerPair(getBoolValue(formAttributes, "usingIntegerPair"));

        List<String> keyStreamFields = new ArrayList<>();
        List<String> keyLookupFields = new ArrayList<>();
        List<Map<String, String>> keyMappingData = getListValue(formAttributes, "keyMappingData");
        for (Map<String, String> fieldMapping : keyMappingData) {
            keyStreamFields.add(fieldMapping.get("source"));
            keyLookupFields.add(fieldMapping.get("target"));
        }

        List<String> valueFields = new ArrayList<>();
        List<String> valueNames = new ArrayList<>();
        List<String> valueDefaults = new ArrayList<>();
        List<Integer> valueDefaultTypes = new ArrayList<>();
        List<Map<String, String>> fieldMappingData = getListValue(formAttributes, "fieldMappingData");
        for (Map<String, String> fieldMapping : fieldMappingData) {
            valueFields.add(fieldMapping.get("target"));
            valueNames.add(fieldMapping.get("fieldName"));
            valueDefaults.add(fieldMapping.get("defaultValue"));
            valueDefaultTypes.add(getValueMetaType(fieldMapping.get("category")));
        }

        streamLookupMeta.setKeystream(keyStreamFields.toArray(new String[0]));
        streamLookupMeta.setKeylookup(keyLookupFields.toArray(new String[0]));
        streamLookupMeta.setValue(valueFields.toArray(new String[0]));
        streamLookupMeta.setValueName(valueNames.toArray(new String[0]));
        streamLookupMeta.setValueDefault(valueDefaults.toArray(new String[0]));
        streamLookupMeta.setValueDefaultType(valueDefaultTypes.stream().mapToInt(Integer::valueOf).toArray());

        getCallbackMap().put(stepName, Map.of(
                "stepMetaInterface", streamLookupMeta,
                "lookupStep", getStringValue(formAttributes, "lookupStep")
        ));
        TransformConvertStrategyFactory.addCallbackStrategy(this);

        StepMeta stepMeta = new StepMeta(stepName, streamLookupMeta);
        if (formAttributes.containsKey("distribute")) {
            stepMeta.setDistributes(getBoolValue(formAttributes, "distribute"));
        }
        mxGeometry geometry = cell.getGeometry();
        stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
        stepMeta.setDraw(true);
        stepMeta.setCopies(parallel);
        return new ResponseMeta(cell.getId(), stepMeta, null, null);
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {
        Iterator<Map.Entry<String, Object>> iterator = getCallbackMap().entrySet().iterator();
        while (iterator.hasNext()) {
            Map<String, Object> callback = (Map<String, Object>) iterator.next().getValue();
            if (!(callback.get("stepMetaInterface") instanceof StreamLookupMeta streamLookupMeta)) {
                continue;
            }

            String lookupStepName = idNameMapping.get((String) callback.get("lookupStep"));
            List<StreamInterface> streams = streamLookupMeta.getStepIOMeta().getInfoStreams();
            streams.get(0).setSubject(lookupStepName);
            streamLookupMeta.searchInfoAndTargetSteps(transMeta.getSteps());
            iterator.remove();
        }
    }

    private int getValueMetaType(String category) {
        if (StringUtils.hasText(category)) {
            return ValueMetaFactory.getIdForValueMeta(category);
        }
        return ValueMetaFactory.getIdForValueMeta("String");
    }
}
