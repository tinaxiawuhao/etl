package com.nxin.framework.converter.kettle.transform.connect;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.sortedmerge.SortedMergeMeta;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class SortedMergeStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "SortedMergeMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (!cell.isVertex() || !"SortedMergeMeta".equalsIgnoreCase(cell.getStyle())) {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }

        Element value = (Element) cell.getValue();
        Map<String, Object> formAttributes = objectMapper.readValue(
                value.getAttribute("form"),
                new TypeReference<>() {
                }
        );

        List<String> fieldNames = new ArrayList<>();
        List<Boolean> ascending = new ArrayList<>();
        List<Map<String, Object>> parameters =
                getListValue(formAttributes, "parameters");
        for (Map<String, Object> parameter : parameters) {
            fieldNames.add(getStringValue(parameter, "field"));
            ascending.add("Y".equalsIgnoreCase(getStringValue(parameter, "asc")));
        }

        SortedMergeMeta sortedMergeMeta = new SortedMergeMeta();
        sortedMergeMeta.allocate(fieldNames.size());
        sortedMergeMeta.setFieldName(fieldNames.toArray(new String[0]));
        boolean[] ascendingFlags = new boolean[ascending.size()];
        for (int index = 0; index < ascending.size(); index++) {
            ascendingFlags[index] = ascending.get(index);
        }
        sortedMergeMeta.setAscending(ascendingFlags);

        StepMeta stepMeta = new StepMeta(
                getStringValue(formAttributes, "name"),
                sortedMergeMeta
        );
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
    }
}
