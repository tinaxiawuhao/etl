package com.nxin.framework.converter.kettle.transform.connect;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.TransformConvertStrategyFactory;
import com.nxin.framework.exception.ConvertException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.Condition;
import org.pentaho.di.core.exception.KettleValueException;
import org.pentaho.di.core.row.ValueMetaAndData;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.joinrows.JoinRowsMeta;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.text.DecimalFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class JoinRowsStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "JoinRowsMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "JoinRowsMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            JoinRowsMeta joinRowsMeta = new JoinRowsMeta();
            joinRowsMeta.setDefault();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            String directory = (String) formAttributes.get("directory");
            String prefix = (String) formAttributes.get("prefix");
            int cacheSize = getIntValue(formAttributes, "cacheSize");
            String mainStep = (String) formAttributes.get("mainStep");
            List<Map<String, Object>> conditions = getListValue(formAttributes, "conditions");

            if (StringUtils.hasLength(directory)) {
                joinRowsMeta.setDirectory(directory);
            }
            if (StringUtils.hasLength(prefix)) {
                joinRowsMeta.setPrefix(prefix);
            }
            joinRowsMeta.setCacheSize(cacheSize);

            if (conditions != null && !conditions.isEmpty()) {
                Map<String, Object> root = conditions.get(0); // 根节点，无逻辑意义
                Condition condition = new Condition();
                deepLoop(condition, root);
                if (!condition.isEmpty()) {
                    joinRowsMeta.setCondition(condition);
                }
            }

            Map<String, Object> joinRowsMetaMap = new HashMap<>(0);
            joinRowsMetaMap.put("stepMetaInterface", joinRowsMeta);
            joinRowsMetaMap.put("mainStep", mainStep);
            getCallbackMap().put(stepName, joinRowsMetaMap);

            StepMeta stepMeta = new StepMeta(stepName, joinRowsMeta);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            mxGeometry geometry = cell.getGeometry();
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);
            TransformConvertStrategyFactory.addCallbackStrategy(this);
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
            Map<String, Object> joinRowsMetaMap = (Map<String, Object>) entry.getValue();
            if (joinRowsMetaMap.get("stepMetaInterface") instanceof JoinRowsMeta) {
                JoinRowsMeta joinRowsMeta = (JoinRowsMeta) joinRowsMetaMap.get("stepMetaInterface");
                String mainStepName = idNameMapping.get((String) joinRowsMetaMap.get("mainStep"));
                if (StringUtils.hasLength(mainStepName)) {
                    joinRowsMeta.setMainStepname(mainStepName);
                    joinRowsMeta.searchInfoAndTargetSteps(transMeta.getSteps());
                }
                iterator.remove();
            }
        }
    }

    private void deepLoop(Condition condition, Map<String, Object> node) {
        List<Map<String, Object>> children = getListValue(node, "children");
        if (children.size() == 0) {
            return;
        }
        for (int i = 0; i < children.size(); i++) {
            Map<String, Object> child = children.get(i);
            Condition childCondition = new Condition();
            if (i > 0) {
                childCondition.setOperator(Condition.OPERATOR_OR);
            }
            build(childCondition, child);
            Condition emptyCondition = new Condition();
            deepLoop(emptyCondition, child);
            if (!emptyCondition.isEmpty()) {
                emptyCondition.setOperator(Condition.OPERATOR_AND);
                childCondition.addCondition(emptyCondition);
            }
            condition.getChildren().add(childCondition);
        }
    }

    private void build(Condition condition, Map<String, Object> child) {
        Map<String, Object> config = (Map<String, Object>) child.get("config");
        if (config == null) {
            return;
        }
        String negate = (String) config.get("negate");
        String leftValuename = (String) config.get("leftValuename");
        String function = (String) config.get("function");
        String rightValuename = (String) config.get("rightValuename");
        Object value = config.get("value");
        String type = (String) config.get("category");
        int length = getIntValue(config, "lengthValue");
        int accuracy = getIntValue(config, "accuracy");
        String format = (String) config.get("format");
        if (negate == null) {
            negate = "N";
        }
        condition.setNegated(negate.equals("Y"));
        condition.setLeftValuename(leftValuename);
        condition.setFunction(Condition.getFunction(function));
        condition.setRightValuename(rightValuename);
        if (value != null && StringUtils.hasLength((String) value)) {
            try {
                if ("Number".equals(type)) {
                    DecimalFormat decimalFormat;
                    if (StringUtils.hasLength(format)) {
                        decimalFormat = new DecimalFormat(format);
                    } else {
                        decimalFormat = new DecimalFormat();
                    }
                    value = decimalFormat.parse((String) value).doubleValue();
                } else if ("Integer".equals(type)) {
                    DecimalFormat decimalFormat;
                    if (StringUtils.hasLength(format)) {
                        decimalFormat = new DecimalFormat(format);
                    } else {
                        decimalFormat = new DecimalFormat();
                    }
                    value = decimalFormat.parse((String) value).longValue();
                } else if ("Date".equals(type)) {
                    SimpleDateFormat sdf = new SimpleDateFormat(format);
                    value = sdf.parse((String) value);
                } else if ("Timestamp".equals(type)) {
                    value = Timestamp.valueOf((String) value);
                } else if ("BigNumber".equals(type)) {
                    DecimalFormat decimalFormat;
                    if (StringUtils.hasLength(format)) {
                        decimalFormat = new DecimalFormat(format);
                    } else {
                        decimalFormat = new DecimalFormat();
                    }
                    decimalFormat.setParseBigDecimal(true);
                    value = decimalFormat.parse((String) value);
                } else if ("Boolean".equals(type)) {
                    value = new Boolean((String) value);
                }
                ValueMetaAndData valueMetaAndData = new ValueMetaAndData("constant", value);
                valueMetaAndData.getValueMeta().setLength(length);
                valueMetaAndData.getValueMeta().setPrecision(accuracy);
                if (StringUtils.hasLength(format)) {
                    valueMetaAndData.getValueMeta().setConversionMask(format);
                }
                condition.setRightExact(valueMetaAndData);
            } catch (ParseException | KettleValueException e) {
                throw new ConvertException(e.getMessage());
            }
        }
    }
}
