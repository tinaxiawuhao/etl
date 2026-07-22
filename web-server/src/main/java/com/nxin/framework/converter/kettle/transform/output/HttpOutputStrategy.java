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
import org.pentaho.di.trans.steps.httppost.HTTPPOSTMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class HttpOutputStrategy extends AbstractTransformConvertStrategy {

    public static final String STYLE = "HttpOutputMeta";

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
            HTTPPOSTMeta httpPostMeta = new HTTPPOSTMeta();
            String stepName = (String) formAttributes.get("name");
            String url = (String) formAttributes.get("url");
            boolean urlInField = getBoolValue(formAttributes, "urlInField");
            String urlField = (String) formAttributes.get("urlField");
            String requestEntity = (String) formAttributes.get("requestEntity");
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
            boolean postAFile = getBoolValue(formAttributes, "postAFile");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);

            httpPostMeta.setUrl(url);
            httpPostMeta.setUrlInField(urlInField);
            httpPostMeta.setUrlField(urlField);
            httpPostMeta.setRequestEntity(requestEntity);
            httpPostMeta.setFieldName(resultFieldName);
            httpPostMeta.setResultCodeFieldName(statusFieldName);
            httpPostMeta.setResponseTimeFieldName(costTimeField);
            httpPostMeta.setResponseHeaderFieldName(responseHeaderField);
            httpPostMeta.setHttpLogin(login);
            httpPostMeta.setHttpPassword(password);
            httpPostMeta.setProxyHost(proxyHost);
            httpPostMeta.setProxyPort(proxyPort);
            httpPostMeta.setSocketTimeout(socketTimeout);
            httpPostMeta.setConnectionTimeout(connectionTimeout);
            httpPostMeta.setEncoding(encoding != null && !encoding.isEmpty() ? encoding : Constant.ENCODING_UTF_8);
            httpPostMeta.setPostAFile(postAFile);

            List<String> argumentFields = new ArrayList<>(0);
            List<String> argumentParams = new ArrayList<>(0);
            List<Map<String, String>> parameters = getListValue(formAttributes, "parameters");
            for (Map<String, String> param : parameters) {
                argumentFields.add(param.get("field"));
                argumentParams.add(param.get("name"));
            }
            httpPostMeta.allocate(argumentFields.size());
            httpPostMeta.setArgumentField(argumentFields.toArray(new String[0]));
            httpPostMeta.setArgumentParameter(argumentParams.toArray(new String[0]));

            List<String> queryFields = new ArrayList<>(0);
            List<String> queryParams = new ArrayList<>(0);
            List<Map<String, String>> queryParameters = getListValue(formAttributes, "queryParameters");
            for (Map<String, String> param : queryParameters) {
                queryFields.add(param.get("field"));
                queryParams.add(param.get("name"));
            }
            httpPostMeta.allocateQuery(queryFields.size());
            httpPostMeta.setQueryField(queryFields.toArray(new String[0]));
            httpPostMeta.setQueryParameter(queryParams.toArray(new String[0]));

            StepMeta stepMeta = new StepMeta(stepName, httpPostMeta);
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
