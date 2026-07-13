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
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.mongodboutput.MongoDbOutputMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class MongodbOutputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "MongoDbOutputMeta";
    }
    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "MongoDbOutputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            MongoDbOutputMeta mongoDbOutputMeta = new MongoDbOutputMeta();
            mongoDbOutputMeta.setAuthenticationPassword((String) formAttributes.get("password"));
            mongoDbOutputMeta.setUseKerberosAuthentication(getBoolValue(formAttributes, "kerberos"));
            mongoDbOutputMeta.setAuthenticationUser((String) formAttributes.get("username"));
            mongoDbOutputMeta.setPort((String) formAttributes.get("port"));
            mongoDbOutputMeta.setHostnames((String) formAttributes.get("host"));
            mongoDbOutputMeta.setUseAllReplicaSetMembers(getBoolValue(formAttributes, "replica"));
            mongoDbOutputMeta.setAuthenticationDatabaseName((String) formAttributes.get("authenticateDB"));
            mongoDbOutputMeta.setBatchInsertSize((String) formAttributes.get("batchInsertSize"));
            mongoDbOutputMeta.setModifierUpdate(getBoolValue(formAttributes, "modifierUpdate"));
            mongoDbOutputMeta.setMulti(getBoolValue(formAttributes, "multiUpdate"));
            mongoDbOutputMeta.setTruncate(getBoolValue(formAttributes, "truncate"));
            mongoDbOutputMeta.setUpdate(getBoolValue(formAttributes, "update"));
            mongoDbOutputMeta.setWriteRetries((String) formAttributes.get("writeRetryTimes"));
            mongoDbOutputMeta.setUpsert(getBoolValue(formAttributes, "upSert"));
            mongoDbOutputMeta.setWriteRetryDelay((String) formAttributes.get("delay"));
            mongoDbOutputMeta.setAuthenticationMechanism((String) formAttributes.get("mechanism"));
            mongoDbOutputMeta.setCollection((String) formAttributes.get("collection"));
            mongoDbOutputMeta.setConnectTimeout((String) formAttributes.get("connectTimeout"));
            mongoDbOutputMeta.setDbName((String) formAttributes.get("database"));
            mongoDbOutputMeta.setJournal(getBoolValue(formAttributes, "journaled"));
            mongoDbOutputMeta.setReadPreference((String) formAttributes.get("readPreference"));
            mongoDbOutputMeta.setSocketTimeout((String) formAttributes.get("socketTimeout"));
            mongoDbOutputMeta.setUseSSLSocketFactory(getBoolValue(formAttributes, "ssl"));
            mongoDbOutputMeta.setWriteConcern((String) formAttributes.get("writeCorn"));
            mongoDbOutputMeta.setWTimeout((String) formAttributes.get("writeCornTimeout"));
            List<Map<String, String>> fieldMappings = getListValue(formAttributes, "fieldMapping");
            List<MongoDbOutputMeta.MongoField> mongoFields = new ArrayList<>(0);
            for (Map<String, String> mapping : fieldMappings) {
                MongoDbOutputMeta.MongoField mongoField = new MongoDbOutputMeta.MongoField();
                mongoField.m_incomingFieldName = mapping.get("source");
                mongoField.m_mongoDocPath = mapping.get("target");
                mongoField.m_useIncomingFieldNameAsMongoFieldName = "Y".equals(mapping.get("useSourceField"));
                mongoField.insertNull = "INSERT_NULL".equals(mapping.get("nullValue"));
                mongoField.m_JSON = "Y".equals(mapping.get("json"));
                mongoField.m_updateMatchField = "Y".equals(mapping.get("match"));
                mongoField.m_modifierUpdateOperation = mapping.get("modifierMode");
                mongoField.m_modifierOperationApplyPolicy = mapping.get("modifierPolicy");
                mongoFields.add(mongoField);
            }
            mongoDbOutputMeta.setMongoFields(mongoFields);
            List<MongoDbOutputMeta.MongoIndex> mongoIndices = new ArrayList<>(0);
            List<Map<String, String>> indices = getListValue(formAttributes, "indices");
            for (Map<String, String> index : indices) {
                MongoDbOutputMeta.MongoIndex mongoIndex = new MongoDbOutputMeta.MongoIndex();
                mongoIndex.m_pathToFields = index.get("index");
                mongoIndex.m_drop = "Drop".equals(index.get("operation"));
                mongoIndex.m_unique = "Y".equals(index.get("unique"));
                mongoIndex.m_sparse = "Y".equals(index.get("sparse"));
                mongoIndices.add(mongoIndex);
            }
            mongoDbOutputMeta.setMongoIndexes(mongoIndices);
            StepMeta stepMeta = new StepMeta((String) formAttributes.get("name"), mongoDbOutputMeta);
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            stepMeta.setCopies(parallel);
            mxGeometry geometry = cell.getGeometry();
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);
            return new ResponseMeta(cell.getId(), stepMeta, null, null);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {

    }
}
