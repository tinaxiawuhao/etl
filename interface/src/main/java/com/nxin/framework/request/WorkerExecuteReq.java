package com.nxin.framework.request;

import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

@Data
public class WorkerExecuteReq implements Serializable {
    private Long etlRunId;
    private Long shellPublishId;
    private Long shellId;
    private Long projectId;
    private String rootPath;
    private List<Map<String, String>> scriptXmlList;
    private List<String> attachmentOrDownloadDirList;
}
