package com.nxin.framework.converter.kettle.transform.input;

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
import org.pentaho.di.trans.steps.http.HTTPMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class HttpInputStrategy extends AbstractTransformConvertStrategy {

    public static final String STYLE = "HttpInputMeta";

    @Override
    public String getCode() {
        return STYLE;
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && STYLE.equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            HTTPMeta httpMeta = new HTTPMeta();
            String stepName = (String) formAttributes.get("name");
            String url = (String) formAttributes.get("url");
            boolean urlInField = getBoolValue(formAttributes, "urlInField");
            String urlField = (String) formAttributes.get("urlField");
            String resultFieldName = (String) formAttributes.get("resultFieldName");
            String statusFieldName = (String) formAttributes.get("statusFieldName");
            String costTimeField = (String) formAttributes.get("costTimeField");
            String responseHeaderField = (String) formAttributes.get("responseHeaderField");
            String login = (String) formAttributes.get("login");
            String password = (String) formAttributes.get("password");
            String proxyHost = (String) formAttributes.get("proxyHost");
            String proxyPort = (String) formAttributes.get("proxyPort");
            String socketTimeout = (String) formAttributes.get("socketTimeout");
            String connectionTimeout = (String) formAttributes.get("connectionTimeout");
            String encoding = (String) formAttributes.get("encoding");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);

            httpMeta.setUrl(url);
            httpMeta.setUrlInField(urlInField);
            httpMeta.setUrlField(urlField);
            httpMeta.setFieldName(resultFieldName);
            httpMeta.setResultCodeFieldName(statusFieldName);
            httpMeta.setResponseTimeFieldName(costTimeField);
            httpMeta.setResponseHeaderFieldName(responseHeaderField);
            httpMeta.setHttpLogin(login);
            httpMeta.setHttpPassword(password);
            httpMeta.setProxyHost(proxyHost);
            httpMeta.setProxyPort(proxyPort);
            httpMeta.setSocketTimeout(socketTimeout);
            httpMeta.setConnectionTimeout(connectionTimeout);
            httpMeta.setEncoding(encoding != null && !encoding.isEmpty() ? encoding : Constant.ENCODING_UTF_8);

            List<String> argumentFields = new ArrayList<>(0);
            List<String> argumentParams = new ArrayList<>(0);
            List<Map<String, String>> parameters = getListValue(formAttributes, "parameters");
            for (Map<String, String> param : parameters) {
                argumentFields.add(param.get("field"));
                argumentParams.add(param.get("name"));
            }
            httpMeta.allocate(argumentFields.size(), 0);
            httpMeta.setArgumentField(argumentFields.toArray(new String[0]));
            httpMeta.setArgumentParameter(argumentParams.toArray(new String[0]));

            List<String> headerFields = new ArrayList<>(0);
            List<String> headerNames = new ArrayList<>(0);
            List<Map<String, String>> headers = getListValue(formAttributes, "headers");
            for (Map<String, String> header : headers) {
                headerFields.add(header.get("field"));
                headerNames.add(header.get("name"));
            }
            httpMeta.setHeaderField(headerFields.toArray(new String[0]));
            httpMeta.setHeaderParameter(headerNames.toArray(new String[0]));

            StepMeta stepMeta = new StepMeta(stepName, httpMeta);
            stepMeta.setCopies(parallel);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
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
