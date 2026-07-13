package com.nxin.framework.service.kettle;

import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.kettle.StepFields;
import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.TransHopMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class StepFieldPreviewService {

    private final KettleGeneratorService kettleGeneratorService;

    public StepFieldPreviewService(KettleGeneratorService kettleGeneratorService) {
        this.kettleGeneratorService = kettleGeneratorService;
    }

    @SuppressWarnings("unchecked")
    public Map<String, StepFields> preview(Shell shell) {
        Map<String, Object> generated = kettleGeneratorService.getTransMeta(shell, false);
        TransMeta transMeta = (TransMeta) generated.get("transMeta");
        Map<String, String> idNameMapping =
                (Map<String, String>) generated.get("idNameMapping");
        Map<String, StepFields> result = new LinkedHashMap<>();
        String circularHopError = findCircularHopError(transMeta);
        if (circularHopError != null) {
            for (String stepId : idNameMapping.keySet()) {
                result.put(stepId, new StepFields(
                        List.of(),
                        List.of(),
                        circularHopError
                ));
            }
            return result;
        }

        for (Map.Entry<String, String> entry : idNameMapping.entrySet()) {
            try {
                StepMeta stepMeta = transMeta.findStep(entry.getValue());
                RowMetaInterface inputFields = transMeta.getPrevStepFields(stepMeta);
                RowMetaInterface outputFields = transMeta.getStepFields(stepMeta);
                List<String> inputFieldNames = Arrays.asList(inputFields.getFieldNames());
                List<String> fieldConflicts = StepFields.detectFieldConflicts(inputFieldNames);
                result.put(entry.getKey(), new StepFields(
                        inputFieldNames,
                        Arrays.asList(outputFields.getFieldNames()),
                        null,
                        fieldConflicts
                ));
            } catch (Exception error) {
                result.put(entry.getKey(), new StepFields(
                        List.of(),
                        List.of(),
                        error.getMessage()
                ));
            }
        }
        return result;
    }

    private String findCircularHopError(TransMeta transMeta) {
        Map<StepMeta, List<StepMeta>> outgoing = new IdentityHashMap<>();
        for (TransHopMeta hop : transMeta.getTransHops()) {
            if (!hop.isEnabled() || hop.getFromStep() == null || hop.getToStep() == null) {
                continue;
            }
            outgoing.computeIfAbsent(hop.getFromStep(), ignored -> new ArrayList<>())
                    .add(hop.getToStep());
        }

        Map<StepMeta, Integer> states = new IdentityHashMap<>();
        List<StepMeta> path = new ArrayList<>();
        for (StepMeta step : transMeta.getSteps()) {
            String cycle = findCycle(step, outgoing, states, path);
            if (cycle != null) {
                return "转换中存在循环连线，无法推导字段：" + cycle;
            }
        }
        return null;
    }

    private String findCycle(StepMeta step,
                             Map<StepMeta, List<StepMeta>> outgoing,
                             Map<StepMeta, Integer> states,
                             List<StepMeta> path) {
        Integer state = states.get(step);
        if (state != null) {
            if (state == 1) {
                int cycleStart = path.indexOf(step);
                List<String> names = new ArrayList<>();
                for (int index = cycleStart; index < path.size(); index++) {
                    names.add(path.get(index).getName());
                }
                names.add(step.getName());
                return String.join(" → ", names);
            }
            return null;
        }

        states.put(step, 1);
        path.add(step);
        for (StepMeta next : outgoing.getOrDefault(step, List.of())) {
            String cycle = findCycle(next, outgoing, states, path);
            if (cycle != null) {
                return cycle;
            }
        }
        path.remove(path.size() - 1);
        states.put(step, 2);
        return null;
    }
}
