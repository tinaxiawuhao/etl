package com.nxin.framework.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

@Data
public class PerformanceVo implements Serializable {
    private int seqNr;
    private Date date;
    private long linesInput;
    private long linesOutput;
    private long linesRead;
    private long linesRejected;
    private long linesUpdated;
    private long linesWritten;
    private long inputBufferSize;
    private long outputBufferSize;
}
