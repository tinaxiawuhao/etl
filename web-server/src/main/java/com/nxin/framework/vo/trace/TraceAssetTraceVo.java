package com.nxin.framework.vo.trace;

import com.nxin.framework.vo.PageVo;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class TraceAssetTraceVo implements Serializable {
    private Long assetId;
    private PageVo<TraceRunVo> runs = new PageVo<>(0, new ArrayList<>());
    private List<TraceAssetVo> upstreamAssets = new ArrayList<>();
    private List<TraceAssetVo> downstreamAssets = new ArrayList<>();

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }
    public PageVo<TraceRunVo> getRuns() { return runs; }
    public void setRuns(PageVo<TraceRunVo> runs) { this.runs = runs; }
    public List<TraceAssetVo> getUpstreamAssets() { return upstreamAssets; }
    public void setUpstreamAssets(List<TraceAssetVo> upstreamAssets) { this.upstreamAssets = upstreamAssets; }
    public List<TraceAssetVo> getDownstreamAssets() { return downstreamAssets; }
    public void setDownstreamAssets(List<TraceAssetVo> downstreamAssets) { this.downstreamAssets = downstreamAssets; }
}
