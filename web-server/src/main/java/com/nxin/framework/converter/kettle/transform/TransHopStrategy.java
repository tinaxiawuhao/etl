package com.nxin.framework.converter.kettle.transform;

import org.springframework.stereotype.Component;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxICell;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransHopMeta;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepErrorMeta;
import org.pentaho.di.trans.step.StepMeta;

import java.util.Map;

@Slf4j
@Component
public class TransHopStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return TransformConvertStrategyFactory.EDGE_CODE;
    }

    public TransHopStrategy() {
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isEdge()) {
            mxICell sourceCell = cell.getSource();
            mxICell targetCell = cell.getTarget();
            Element sourceValue = (Element) sourceCell.getValue();
            Element targetValue = (Element) targetCell.getValue();
            Map<String, Object> sourceAttributes = objectMapper.readValue(sourceValue.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            Map<String, Object> targetAttributes = objectMapper.readValue(targetValue.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String sourceName = (String) sourceAttributes.get("name");
            String targetName = (String) targetAttributes.get("name");
            StepMeta sourceStep = transMeta.findStep(sourceName);
            StepMeta targetStep = transMeta.findStep(targetName);

            if (sourceValue.hasAttribute("error")) {
                Map<String, Object> errorAttributes = objectMapper.readValue(sourceValue.getAttribute("error"), new TypeReference<Map<String, Object>>() {
                });
                // 前端 error 属性格式: { "targetCellId": true }
                // 仅当当前目标节点被标记为异常输出时才创建 StepErrorMeta
                String targetCellId = targetCell.getId();
                if (Boolean.TRUE.equals(errorAttributes.get(targetCellId))) {
                    StepErrorMeta errorMeta = new StepErrorMeta(transMeta, sourceStep, targetStep);
                    errorMeta.setEnabled(true);
                    errorMeta.setSourceStep(sourceStep);
                    errorMeta.setTargetStep(targetStep);
                    sourceStep.setStepErrorMeta(errorMeta);
                }
            }
            TransHopMeta transHopMeta = new TransHopMeta(sourceStep, targetStep);
            return new ResponseMeta(cell.getId(), transHopMeta);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {

    }
}
