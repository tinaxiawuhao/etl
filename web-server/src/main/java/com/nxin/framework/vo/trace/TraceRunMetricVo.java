package com.nxin.framework.vo.trace;

import java.io.Serializable;

public class TraceRunMetricVo implements Serializable {
    private Long id;
    private String stepName;
    private String stepCopy;
    private Long linesRead;
    private Long linesWritten;
    private Long linesInput;
    private Long linesOutput;
    private Long linesUpdated;
    private Long linesRejected;
    private Long errors;
    private Long durationMs;
    private String speed;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getStepName() { return stepName; }
    public void setStepName(String stepName) { this.stepName = stepName; }
    public String getStepCopy() { return stepCopy; }
    public void setStepCopy(String stepCopy) { this.stepCopy = stepCopy; }
    public Long getLinesRead() { return linesRead; }
    public void setLinesRead(Long linesRead) { this.linesRead = linesRead; }
    public Long getLinesWritten() { return linesWritten; }
    public void setLinesWritten(Long linesWritten) { this.linesWritten = linesWritten; }
    public Long getLinesInput() { return linesInput; }
    public void setLinesInput(Long linesInput) { this.linesInput = linesInput; }
    public Long getLinesOutput() { return linesOutput; }
    public void setLinesOutput(Long linesOutput) { this.linesOutput = linesOutput; }
    public Long getLinesUpdated() { return linesUpdated; }
    public void setLinesUpdated(Long linesUpdated) { this.linesUpdated = linesUpdated; }
    public Long getLinesRejected() { return linesRejected; }
    public void setLinesRejected(Long linesRejected) { this.linesRejected = linesRejected; }
    public Long getErrors() { return errors; }
    public void setErrors(Long errors) { this.errors = errors; }
    public Long getDurationMs() { return durationMs; }
    public void setDurationMs(Long durationMs) { this.durationMs = durationMs; }
    public String getSpeed() { return speed; }
    public void setSpeed(String speed) { this.speed = speed; }
}
