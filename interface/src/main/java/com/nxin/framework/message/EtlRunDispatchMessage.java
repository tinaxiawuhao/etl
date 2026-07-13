package com.nxin.framework.message;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class EtlRunDispatchMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    private String messageId;
    private Long etlRunId;
    private String runType;
    private Integer retryCount;
    private LocalDateTime publishTime;
    private List<String> attachmentOrDownloadDirList;
    private Map<String, String> headers;
}
