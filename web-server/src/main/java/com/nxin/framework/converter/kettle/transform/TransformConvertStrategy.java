package com.nxin.framework.converter.kettle.transform;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.mxgraph.model.mxCell;
import org.pentaho.di.trans.TransMeta;

import java.util.Map;

public interface TransformConvertStrategy {

    String getCode();

    ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException;

    void callback(TransMeta transMeta, Map<String, String> idNameMapping);
}
