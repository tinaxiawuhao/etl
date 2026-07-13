package com.nxin.framework.converter.kettle.job;

import com.mxgraph.model.mxCell;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import org.pentaho.di.job.JobMeta;

import java.io.IOException;

public interface JobConvertStrategy {

    String getCode();

    ResponseMeta parse(mxCell cell, JobMeta jobMeta) throws IOException;

    void callback(JobMeta jobMeta);
}
