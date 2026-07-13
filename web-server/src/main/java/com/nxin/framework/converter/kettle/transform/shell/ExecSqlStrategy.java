package com.nxin.framework.converter.kettle.transform.shell;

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
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.sql.ExecSQLMeta;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
public class ExecSqlStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "ExecSQLMeta";
    }
    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "ExecSQLMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            ExecSQLMeta execSQLMeta = new ExecSQLMeta();
            List<String> sqlParameters = new ArrayList<>(0);
            String stepName = (String) formAttributes.get("name");
            String sql = (String) formAttributes.get("sql");
            boolean executeEachInputRow = getBoolValue(formAttributes, "executeEachInputRow");
            boolean executeInOneStatement = getBoolValue(formAttributes, "executeInOneStatement");
            boolean variableReplace = getBoolValue(formAttributes, "variableReplace");
            boolean bindParameters = getBoolValue(formAttributes, "bindParameters");
            boolean quoteString = getBoolValue(formAttributes, "quoteString");

            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            int databaseId = getIntValue(formAttributes, "datasource");
            DatabaseMeta databaseMeta = resolveDatabaseMeta(databaseId);
            execSQLMeta.setSql(sql);
            execSQLMeta.setDatabaseMeta(databaseMeta);
            execSQLMeta.setParams(bindParameters);
            execSQLMeta.setExecutedEachInputRow(executeEachInputRow);
            execSQLMeta.setQuoteString(quoteString);
            execSQLMeta.setSingleStatement(executeInOneStatement);
            execSQLMeta.setVariableReplacementActive(variableReplace);
            if (executeEachInputRow) {
                List<Map<String, String>> searchMappingData = getListValue(formAttributes, "parameters");
                for (Map<String, String> fieldMapping : searchMappingData) {
                    sqlParameters.add(fieldMapping.get("parameter"));
                }
            }
            execSQLMeta.setArguments(sqlParameters.toArray(new String[0]));

            StepMeta stepMeta = new StepMeta(stepName, execSQLMeta);
            mxGeometry geometry = cell.getGeometry();
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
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
