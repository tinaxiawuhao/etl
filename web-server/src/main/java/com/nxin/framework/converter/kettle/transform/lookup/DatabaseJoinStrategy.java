package com.nxin.framework.converter.kettle.transform.lookup;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.entity.basic.Datasource;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.utils.DatabaseMetaUtils;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.core.encryption.Encr;
import org.pentaho.di.core.row.value.ValueMetaFactory;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.databasejoin.DatabaseJoinMeta;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
public class DatabaseJoinStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "DatabaseJoinMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "DatabaseJoinMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            List<String> parameterFields = new ArrayList<>(0);
            List<Integer> parameterFieldCategory = new ArrayList<>(0);
            DatabaseJoinMeta databaseJoinMeta = new DatabaseJoinMeta();
            String stepName = (String) formAttributes.get("name");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            int databaseId = getIntValue(formAttributes, "datasource");
            String sql = (String) formAttributes.get("sql");
            int returnRows = getIntValue(formAttributes, "returnRows");
            boolean outerJoin = getBoolValue(formAttributes, "outerJoin");
            boolean variableReplacementActive = getBoolValue(formAttributes, "variableReplacementActive");
            databaseJoinMeta.setSql(sql);
            databaseJoinMeta.setOuterJoin(outerJoin);
            databaseJoinMeta.setVariableReplace(variableReplacementActive);
            databaseJoinMeta.setRowLimit(returnRows);

            DatabaseMeta databaseMeta = resolveDatabaseMeta(databaseId);
            List<Map<String, String>> fieldMappingData = getListValue(formAttributes, "parameters");
            for (Map<String, String> fieldMapping : fieldMappingData) {
                parameterFields.add(fieldMapping.get("field"));
                parameterFieldCategory.add(ValueMetaFactory.getIdForValueMeta(fieldMapping.get("category")));
            }
            databaseJoinMeta.setParameterField(parameterFields.toArray(new String[0]));
            databaseJoinMeta.setParameterType(parameterFieldCategory.stream().mapToInt(Integer::valueOf).toArray());
            databaseJoinMeta.setDatabaseMeta(databaseMeta);
            StepMeta stepMeta = new StepMeta(stepName, databaseJoinMeta);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            mxGeometry geometry = cell.getGeometry();
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);
            stepMeta.setCopies(parallel);
            return new ResponseMeta(cell.getId(), stepMeta, databaseMeta, null);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {

    }
}
