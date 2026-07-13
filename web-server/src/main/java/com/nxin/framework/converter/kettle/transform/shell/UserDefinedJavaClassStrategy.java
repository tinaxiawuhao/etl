package com.nxin.framework.converter.kettle.transform.shell;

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
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.switchcase.SwitchCaseMeta;
import org.pentaho.di.trans.steps.userdefinedjavaclass.InfoStepDefinition;
import org.pentaho.di.trans.steps.userdefinedjavaclass.TargetStepDefinition;
import org.pentaho.di.trans.steps.userdefinedjavaclass.UserDefinedJavaClassDef;
import org.pentaho.di.trans.steps.userdefinedjavaclass.UserDefinedJavaClassMeta;

import java.util.*;

@Slf4j
@Component
public class UserDefinedJavaClassStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "UserDefinedJavaClassMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "UserDefinedJavaClassMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            UserDefinedJavaClassMeta userDefinedJavaClassMeta = new UserDefinedJavaClassMeta();
            String stepName = (String) formAttributes.get("name");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            String script = (String) formAttributes.get("script");
            UserDefinedJavaClassDef userDefinedJavaClassDef = new UserDefinedJavaClassDef(UserDefinedJavaClassDef.ClassType.TRANSFORM_CLASS, "Processor", script);
            List<UserDefinedJavaClassDef> userDefinedJavaClassDefs = Arrays.asList(userDefinedJavaClassDef);
            userDefinedJavaClassMeta.replaceDefinitions(userDefinedJavaClassDefs);
            List<Map<String, Object>> outputFields = getListValue(formAttributes, "outputFields");
            List<UserDefinedJavaClassMeta.FieldInfo> fieldInfos = new ArrayList<>(0);
            for (Map<String, Object> fieldMapping : outputFields) {
                String field = (String) fieldMapping.get("field");
                String category = (String) fieldMapping.get("category");
                int lengthValue = getIntValue(fieldMapping, "lengthValue");
                int accuracy = getIntValue(fieldMapping, "accuracy");
                fieldInfos.add(new UserDefinedJavaClassMeta.FieldInfo(field, ValueMetaFactory.getIdForValueMeta(category), lengthValue, accuracy));
            }
            userDefinedJavaClassMeta.replaceFields(fieldInfos);
            userDefinedJavaClassMeta.getInfoStepDefinitions().clear();
            List<Map<String, String>> infoSteps = getListValue(formAttributes, "infoSteps");
            List<Map<String, String>> targetSteps = getListValue(formAttributes, "targetSteps");
            if (!infoSteps.isEmpty() || !targetSteps.isEmpty()) {
                Map<String, Object> userDefinedJavaClassMetaMap = new HashMap<>(0);
                userDefinedJavaClassMetaMap.put("stepMetaInterface", userDefinedJavaClassDef);
                Map<String, String> previousStepMap = new HashMap<>(0);
                userDefinedJavaClassMetaMap.put("previousStep", previousStepMap);
                for (Map<String, String> infoStep : infoSteps) {
                    InfoStepDefinition stepDefinition = new InfoStepDefinition();
                    previousStepMap.put(infoStep.get("tag"), infoStep.get("step"));
                    stepDefinition.tag = infoStep.get("tag");
                    stepDefinition.description = infoStep.get("description");
                    userDefinedJavaClassMeta.getInfoStepDefinitions().add(stepDefinition);
                }
                userDefinedJavaClassMeta.getTargetStepDefinitions().clear();
                Map<String, String> nextStepMap = new HashMap<>(0);
                userDefinedJavaClassMetaMap.put("nextStep", nextStepMap);
                for (Map<String, String> targetStep : targetSteps) {
                    TargetStepDefinition stepDefinition = new TargetStepDefinition();
                    nextStepMap.put(targetStep.get("tag"), targetStep.get("step"));
                    stepDefinition.tag = targetStep.get("tag");
                    stepDefinition.description = targetStep.get("description");
                    userDefinedJavaClassMeta.getTargetStepDefinitions().add(stepDefinition);
                }
            }
            TransformConvertStrategyFactory.addCallbackStrategy(this);
            StepMeta stepMeta = new StepMeta(stepName, userDefinedJavaClassMeta);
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
            Map<String, Object> tableInputMetaMap = (Map<String, Object>) entry.getValue();
            if (tableInputMetaMap.get("stepMetaInterface") instanceof UserDefinedJavaClassMeta) {
                UserDefinedJavaClassMeta userDefinedJavaClassMeta = (UserDefinedJavaClassMeta) tableInputMetaMap.get("stepMetaInterface");
                Map<String, String> previousStep = (Map<String, String>) tableInputMetaMap.get("previousStep");
                Map<String, String> nextStep = (Map<String, String>) tableInputMetaMap.get("nextStep");
                for (InfoStepDefinition infoStepDefinition : userDefinedJavaClassMeta.getInfoStepDefinitions()) {
                    infoStepDefinition.stepMeta = transMeta.findStep(idNameMapping.get(previousStep.get(infoStepDefinition.tag)));
                }
                for (TargetStepDefinition targetStepDefinition : userDefinedJavaClassMeta.getTargetStepDefinitions()) {
                    targetStepDefinition.stepMeta = transMeta.findStep(idNameMapping.get(nextStep.get(targetStepDefinition.tag)));
                }
                iterator.remove();
            }
        }
    }
}
