package com.nxin.framework.converter.kettle.transform.convert;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.enums.Constant;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.row.value.ValueMetaFactory;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.calculator.CalculatorMeta;
import org.pentaho.di.trans.steps.calculator.CalculatorMetaFunction;
import org.w3c.dom.Element;

import java.util.List;
import java.util.Map;

/**
 * CalculatorMeta — 字段计算步骤转换策略
 *
 * 将前端 mxCell 中的表单数据转换为 Pentaho {@link CalculatorMeta} 步骤元数据。
 * 支持 89 种内置计算函数（数学运算、字符串处理、日期计算、编码、校验和等）。
 */
@Slf4j
@Component
public class CalculatorStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "CalculatorMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "CalculatorMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            CalculatorMeta calculatorMeta = new CalculatorMeta();

            Map<String, Object> formAttributes = objectMapper.readValue(
                    value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
                    });

            String stepName = (String) formAttributes.get("name");

            // ─── 计算函数列表 ──────────────────────────────────────────────
            List<Map<String, Object>> calcData = getListValue(formAttributes, "calculations");
            CalculatorMetaFunction[] functions = new CalculatorMetaFunction[calcData.size()];

            for (int i = 0; i < calcData.size(); i++) {
                Map<String, Object> row = calcData.get(i);
                CalculatorMetaFunction func = new CalculatorMetaFunction();

                func.setFieldName((String) row.get("fieldName"));

                // 前端 calcType 值就是 Pentaho calc_desc 原始字符串，直接查找
                String calcTypeDesc = (String) row.get("calcType");
                func.setCalcType(CalculatorMetaFunction.getCalcFunctionType(calcTypeDesc));

                func.setFieldA((String) row.get("fieldA"));
                func.setFieldB((String) row.get("fieldB"));
                func.setFieldC((String) row.get("fieldC"));

                // 值类型
                String valueTypeStr = (String) row.get("valueType");
                if (valueTypeStr != null && !valueTypeStr.isEmpty()) {
                    func.setValueType(ValueMetaFactory.getIdForValueMeta(valueTypeStr));
                }

                func.setValueLength(getIntValue(row, "valueLength"));
                func.setValuePrecision(getIntValue(row, "valuePrecision"));

                // 是否从结果中移除
                boolean removed = getBoolValue(row, "removedFromResult");
                func.setRemovedFromResult(removed);

                func.setConversionMask((String) row.get("conversionMask"));
                func.setDecimalSymbol((String) row.get("decimalSymbol"));
                func.setGroupingSymbol((String) row.get("groupingSymbol"));
                func.setCurrencySymbol((String) row.get("currencySymbol"));

                functions[i] = func;
            }

            calculatorMeta.setCalculation(functions);

            // ─── 步骤元数据 ───────────────────────────────────────────────
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            StepMeta stepMeta = new StepMeta(stepName, calculatorMeta);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            stepMeta.setCopies(parallel);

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
        // 计算器步骤无需跨步骤连线回调
    }
}
