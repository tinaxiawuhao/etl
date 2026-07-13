package com.nxin.framework.converter.kettle.transform.lookup;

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
import org.pentaho.di.trans.steps.rest.RestMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class RestStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "RestMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "RestMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            List<String> headerFields = new ArrayList<>(0);
            List<String> headerNames = new ArrayList<>(0);
            RestMeta restMeta = new RestMeta();
            String stepName = (String) formAttributes.get("name");
            String url = (String) formAttributes.get("url");
            String urlField = (String) formAttributes.get("urlField");
            String method = (String) formAttributes.get("method");
            boolean methodInStream = getBoolValue(formAttributes, "methodInStream");
            String methodField = (String) formAttributes.get("methodField");
            String body = (String) formAttributes.get("body");
            String applicationType = (String) formAttributes.get("applicationType");
            String resultFieldName = (String) formAttributes.get("resultFieldName");
            String statusFieldName = (String) formAttributes.get("statusFieldName");
            String costTimeField = (String) formAttributes.get("costTimeField");
            String responseHeaderField = (String) formAttributes.get("responseHeaderField");
            String login = (String) formAttributes.get("login");
            String password = (String) formAttributes.get("password");
            boolean preemptive = getBoolValue(formAttributes, "preemptive");
            String proxyHost = (String) formAttributes.get("proxyHost");
            String proxyPort = (String) formAttributes.get("proxyPort");
            restMeta.setUrlInField(true);
            restMeta.setUrl(url);
            restMeta.setUrlField(urlField);
            restMeta.setMethod(method);
            restMeta.setDynamicMethod(methodInStream);
            restMeta.setMethodFieldName(methodField);
            restMeta.setBodyField(body);
            restMeta.setApplicationType(applicationType);
            restMeta.setFieldName(resultFieldName);
            restMeta.setResultCodeFieldName(statusFieldName);
            restMeta.setResponseTimeFieldName(costTimeField);
            restMeta.setResponseHeaderFieldName(responseHeaderField);
            restMeta.setHttpLogin(login);
            restMeta.setHttpPassword(password);
            restMeta.setPreemptive(preemptive);
            restMeta.setProxyHost(proxyHost);
            restMeta.setProxyPort(proxyPort);
            List<Map<String, String>> headers = getListValue(formAttributes, "headers");
            for (Map<String, String> header : headers) {
                headerFields.add(header.get("field"));
                headerNames.add(header.get("name"));
            }
            restMeta.setHeaderField(headerFields.toArray(new String[0]));
            restMeta.setHeaderName(headerNames.toArray(new String[0]));
            StepMeta stepMeta = new StepMeta(stepName, restMeta);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            mxGeometry geometry = cell.getGeometry();
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            stepMeta.setCopies(parallel);
            return new ResponseMeta(cell.getId(), stepMeta, null, null);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {

    }
}
