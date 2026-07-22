package com.nxin.framework.converter.kettle.transform.output;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.entity.basic.Datasource;
import com.nxin.framework.utils.DatabaseMetaUtils;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.sqlfileoutput.SQLFileOutputMeta;

import java.util.Map;

@Slf4j
@Component
public class SqlFileOutputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "SQLFileOutputMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "SQLFileOutputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            SQLFileOutputMeta meta = new SQLFileOutputMeta();
            String stepName = (String) formAttributes.get("name");
            int databaseId = getIntValue(formAttributes, "datasource");
            String filename = getStringValue(formAttributes, "filename");
            String suffix = getStringValue(formAttributes, "suffix", "sql");
            String tablename = getStringValue(formAttributes, "tablename");
            String encoding = getStringValue(formAttributes, "encoding", "UTF-8");
            String dateFormat = getStringValue(formAttributes, "dateFormat", "yyyy/MM/dd");
            boolean append = getBoolValue(formAttributes, "append", false);
            boolean createTable = getBoolValue(formAttributes, "createTable", false);
            boolean truncateTable = getBoolValue(formAttributes, "truncateTable", false);
            boolean startNewLine = getBoolValue(formAttributes, "startNewLine", false);
            boolean addToResult = getBoolValue(formAttributes, "addToResult", false);
            boolean createParentFolder = getBoolValue(formAttributes, "createParentFolder", true);
            boolean doNotOpenNewFileInit = getBoolValue(formAttributes, "doNotOpenNewFileInit", false);
            int splitEvery = getIntValue(formAttributes, "splitEvery", 0);
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL, 1);

            DatabaseMeta databaseMeta = resolveDatabaseMeta(databaseId);
            if (databaseMeta != null) {
                meta.setDatabaseMeta(databaseMeta);
            }
            meta.setFileName(filename);
            meta.setExtension(suffix);
            meta.setTablename(tablename);
            meta.setEncoding(encoding);
            meta.setDateFormat(dateFormat);
            meta.setFileAppended(append);
            meta.setCreateTable(createTable);
            meta.setTruncateTable(truncateTable);
            meta.setStartNewLine(startNewLine);
            meta.setAddToResult(addToResult);
            meta.setCreateParentFolder(createParentFolder);
            meta.setDoNotOpenNewFileInit(doNotOpenNewFileInit);
            meta.setSplitEvery(splitEvery);

            StepMeta stepMeta = new StepMeta(stepName, meta);
            stepMeta.setCopies(parallel);
            if (formAttributes.containsKey("distribute")) {
                stepMeta.setDistributes(getBoolValue(formAttributes, "distribute"));
            }
            mxGeometry geometry = cell.getGeometry();
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);
            return new ResponseMeta(cell.getId(), stepMeta, databaseMeta, null);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {
    }
}
