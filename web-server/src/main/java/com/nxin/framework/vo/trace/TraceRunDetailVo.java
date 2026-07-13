package com.nxin.framework.vo.trace;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class TraceRunDetailVo implements Serializable {
    private TraceRunVo run;
    private List<TraceRunRelationVo> relations = new ArrayList<>();
    private List<TraceRunMetricVo> metrics = new ArrayList<>();

    public TraceRunVo getRun() { return run; }
    public void setRun(TraceRunVo run) { this.run = run; }
    public List<TraceRunRelationVo> getRelations() { return relations; }
    public void setRelations(List<TraceRunRelationVo> relations) { this.relations = relations; }
    public List<TraceRunMetricVo> getMetrics() { return metrics; }
    public void setMetrics(List<TraceRunMetricVo> metrics) { this.metrics = metrics; }
}
