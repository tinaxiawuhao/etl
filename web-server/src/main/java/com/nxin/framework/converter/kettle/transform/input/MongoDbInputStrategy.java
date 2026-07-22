package com.nxin.framework.converter.kettle.transform.input;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.mongodbinput.MongoDbInputMeta;

import java.util.Map;

@Slf4j
@Component
public class MongoDbInputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "MongoDbInputMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "MongoDbInputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            MongoDbInputMeta meta = new MongoDbInputMeta();
            String stepName = (String) formAttributes.get("name");
            String host = getStringValue(formAttributes, "host");
            String port = getStringValue(formAttributes, "port", "27017");
            String database = getStringValue(formAttributes, "database");
            String collection = getStringValue(formAttributes, "collection");
            String username = getStringValue(formAttributes, "username");
            String password = getStringValue(formAttributes, "password");
            String authenticateDB = getStringValue(formAttributes, "authenticateDB");
            String mechanism = getStringValue(formAttributes, "mechanism");
            String jsonQuery = getStringValue(formAttributes, "jsonQuery");
            String fieldsName = getStringValue(formAttributes, "fieldsName");
            String jsonFieldName = getStringValue(formAttributes, "jsonFieldName");
            boolean outputJson = getBoolValue(formAttributes, "outputJson", false);
            boolean queryIsPipeline = getBoolValue(formAttributes, "queryIsPipeline", false);
            boolean executeForEachIncomingRow = getBoolValue(formAttributes, "executeForEachIncomingRow", false);
            String connectTimeout = getStringValue(formAttributes, "connectTimeout", "0");
            String socketTimeout = getStringValue(formAttributes, "socketTimeout", "0");
            boolean ssl = getBoolValue(formAttributes, "ssl", false);
            boolean replica = getBoolValue(formAttributes, "replica", false);
            boolean kerberos = getBoolValue(formAttributes, "kerberos", false);
            int parallel = getIntValue(formAttributes, "parallel", 1);

            meta.setHostnames(host);
            meta.setPort(port);
            meta.setDbName(database);
            meta.setCollection(collection);
            meta.setAuthenticationUser(username);
            meta.setAuthenticationPassword(password);
            meta.setAuthenticationDatabaseName(authenticateDB);
            meta.setAuthenticationMechanism(mechanism.isEmpty() ? null : mechanism);
            meta.setJsonQuery(jsonQuery);
            meta.setFieldsName(fieldsName);
            meta.setJsonFieldName(jsonFieldName);
            meta.setOutputJson(outputJson);
            meta.setQueryIsPipeline(queryIsPipeline);
            meta.setExecuteForEachIncomingRow(executeForEachIncomingRow);
            meta.setConnectTimeout(connectTimeout);
            meta.setSocketTimeout(socketTimeout);
            meta.setUseSSLSocketFactory(ssl);
            meta.setUseAllReplicaSetMembers(replica);
            meta.setUseKerberosAuthentication(kerberos);

            StepMeta stepMeta = new StepMeta(stepName, meta);
            stepMeta.setCopies(parallel);
            if (formAttributes.containsKey("distribute")) {
                stepMeta.setDistributes(getBoolValue(formAttributes, "distribute"));
            }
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
    }
}
