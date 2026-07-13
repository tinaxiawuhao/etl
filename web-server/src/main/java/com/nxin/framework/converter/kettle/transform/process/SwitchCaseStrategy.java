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
import org.pentaho.di.core.row.value.ValueMetaFactory;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepIOMeta;
import org.pentaho.di.trans.step.StepIOMetaInterface;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.errorhandling.Stream;
import org.pentaho.di.trans.step.errorhandling.StreamInterface;
import org.pentaho.di.trans.steps.mergejoin.MergeJoinMeta;
import org.pentaho.di.trans.steps.switchcase.SwitchCaseMeta;
import org.pentaho.di.trans.steps.switchcase.SwitchCaseTarget;
import org.pentaho.di.trans.steps.tableinput.TableInputMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class SwitchCaseStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "SwitchCaseMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "SwitchCaseMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            List<SwitchCaseTarget> switchCaseTargets = new ArrayList<>(0);
            String stepName = (String) formAttributes.get("name");
            String switchField = (String) formAttributes.get("field");
            boolean useStringIn = getBoolValue(formAttributes, "useStringIn");
            String category = (String) formAttributes.get("category");
            String mask = (String) formAttributes.get("mask");
            String decimalSymbol = (String) formAttributes.get("decimalSymbol");
            String groupBy = (String) formAttributes.get("groupBy");
            String defaultNextStep = (String) formAttributes.get("nextStep");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            List<Map<String, String>> cases = getListValue(formAttributes, "cases");
            for (Map<String, String> item : cases) {
                SwitchCaseTarget switchCaseTarget = new SwitchCaseTarget();
//                switchCaseTarget.caseTargetStepname = item.get("step");
//                switchCaseTarget.caseValue = item.get("value");
                switchCaseTargets.add(switchCaseTarget);
            }
            SwitchCaseMeta switchCaseMeta = new SwitchCaseMeta();
            switchCaseMeta.setFieldname(switchField);
            switchCaseMeta.setContains(useStringIn);
            switchCaseMeta.setCaseValueType(ValueMetaFactory.getIdForValueMeta(category));
            switchCaseMeta.setCaseValueFormat(mask);
            switchCaseMeta.setCaseValueDecimal(decimalSymbol);
            switchCaseMeta.setCaseValueGroup(groupBy);
            // 先使用ID存储步骤，在回调方法中再重置步骤名称
//            switchCaseMeta.setDefaultTargetStepname(defaultNextStep);
            switchCaseMeta.setCaseTargets(switchCaseTargets);
            Map<String, Object> switchCaseMetaMap = new HashMap<>(0);
            switchCaseMetaMap.put("stepMetaInterface", switchCaseMeta);
            switchCaseMetaMap.put("cases", cases);
            switchCaseMetaMap.put("defaultNextStep", defaultNextStep);
            getCallbackMap().put(stepName, switchCaseMetaMap);
            StepMeta stepMeta = new StepMeta(stepName, switchCaseMeta);
            TransformConvertStrategyFactory.addCallbackStrategy(this);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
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
            Map<String, Object> switchCaseMetaMap = (Map<String, Object>) entry.getValue();
            if (switchCaseMetaMap.get("stepMetaInterface") instanceof SwitchCaseMeta) {
                SwitchCaseMeta switchCaseMeta = (SwitchCaseMeta) switchCaseMetaMap.get("stepMetaInterface");
                List<Map<String, String>> cases = (List<Map<String, String>>) switchCaseMetaMap.get("cases");
                String defaultNextStep = (String) switchCaseMetaMap.get("defaultNextStep");
                StepIOMetaInterface stepIOMeta = new StepIOMeta( true, true, false, false, false, false );
                List<StreamInterface> infoStreams = switchCaseMeta.getStepIOMeta().getTargetStreams();
                for (int i = 0; i < cases.size(); i++) {
                    SwitchCaseTarget switchCaseTarget = (SwitchCaseTarget) infoStreams.get(i).getSubject();
                    switchCaseTarget.caseValue = cases.get(i).get("value");
                    switchCaseTarget.caseTargetStepname = idNameMapping.get(cases.get(i).get("step"));
                }
                for ( StreamInterface infoStream : infoStreams ) {
                    stepIOMeta.addStream( new Stream( infoStream ) );
                }
                switchCaseMeta.setDefaultTargetStepname(idNameMapping.get(defaultNextStep));
                switchCaseMeta.setStepIOMeta(stepIOMeta);
                switchCaseMeta.searchInfoAndTargetSteps(transMeta.getSteps());
                iterator.remove();
            }
        }
    }
}
