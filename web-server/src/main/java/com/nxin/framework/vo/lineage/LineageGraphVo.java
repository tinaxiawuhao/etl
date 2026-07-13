package com.nxin.framework.vo.lineage;

import java.util.ArrayList;
import java.util.List;

public class LineageGraphVo {
    private List<LineageGraphNodeVo> nodes = new ArrayList<>();
    private List<LineageGraphEdgeVo> edges = new ArrayList<>();
    private List<LineageRelationVo> relations = new ArrayList<>();

    public List<LineageGraphNodeVo> getNodes() { return nodes; }
    public void setNodes(List<LineageGraphNodeVo> nodes) { this.nodes = nodes; }
    public List<LineageGraphEdgeVo> getEdges() { return edges; }
    public void setEdges(List<LineageGraphEdgeVo> edges) { this.edges = edges; }
    public List<LineageRelationVo> getRelations() { return relations; }
    public void setRelations(List<LineageRelationVo> relations) { this.relations = relations; }
}
