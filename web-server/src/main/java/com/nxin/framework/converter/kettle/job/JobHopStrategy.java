package com.nxin.framework.converter.kettle.job;

import org.springframework.stereotype.Component;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxICell;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.job.JobHopMeta;
import org.pentaho.di.job.JobMeta;
import org.pentaho.di.job.entry.JobEntryCopy;

import java.io.IOException;
import java.util.Map;

@Slf4j
@Component
public class JobHopStrategy extends AbstractJobConvertStrategy {
    private static final String HOP_UNCONDITIONAL = "0";
    private static final String HOP_TRUE = "1";
    private static final String HOP_FALSE = "2";

    @Override
    public String getCode() {
        return JobConvertStrategyFactory.EDGE_CODE;
    }

    public JobHopStrategy() {
    }

    @Override
    public ResponseMeta parse(mxCell cell, JobMeta jobMeta) throws IOException {
        if (cell.isEdge()) {
            mxICell sourceCell = cell.getSource();
            mxICell targetCell = cell.getTarget();
            Element sourceValue = (Element) sourceCell.getValue();
            Element targetValue = (Element) targetCell.getValue();
            Map<String, Object> sourceAttributes = objectMapper.readValue(sourceValue.getAttribute("form"), new TypeReference<>() {
            });
            Map<String, Object> targetAttributes = objectMapper.readValue(targetValue.getAttribute("form"), new TypeReference<>() {
            });
            String sourceName;
            if ("JobEntrySpecial".equals(sourceCell.getStyle())) {
                sourceName = "Start";
            } else {
                sourceName = (String) sourceAttributes.get("name");
            }
            String targetName = (String) targetAttributes.get("name");
            JobEntryCopy sourceJobEntryCopy = jobMeta.findJobEntry(sourceName);
            JobEntryCopy targetJobEntryCopy = jobMeta.findJobEntry(targetName);
            JobHopMeta transHopMeta = new JobHopMeta(sourceJobEntryCopy, targetJobEntryCopy);
            applyHopCondition(transHopMeta, sourceValue, targetCell.getId());
            return new ResponseMeta(cell.getId(), transHopMeta);
        } else {
            throw new UnsupportedJobComponentException(cell.getStyle());
        }
    }

    private void applyHopCondition(JobHopMeta hop, Element sourceValue, String targetCellId) throws IOException {
        if (!sourceValue.hasAttribute("link")) {
            hop.setUnconditional();
            return;
        }
        Map<String, Object> linkMap = objectMapper.readValue(sourceValue.getAttribute("link"), new TypeReference<>() {
        });
        Object conditionValue = linkMap.get(targetCellId);
        if (conditionValue == null) {
            hop.setUnconditional();
            return;
        }
        switch (String.valueOf(conditionValue)) {
            case HOP_TRUE -> {
                hop.setConditional();
                hop.setEvaluation(true);
            }
            case HOP_FALSE -> {
                hop.setConditional();
                hop.setEvaluation(false);
            }
            case HOP_UNCONDITIONAL -> hop.setUnconditional();
            default -> {
                log.warn("未知 Job Hop 条件值：{}，按无条件连线处理", conditionValue);
                hop.setUnconditional();
            }
        }
    }

    @Override
    public void callback(JobMeta jobMeta) {

    }
}
