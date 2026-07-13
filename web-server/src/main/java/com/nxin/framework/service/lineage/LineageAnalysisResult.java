package com.nxin.framework.service.lineage;

import java.util.ArrayList;
import java.util.List;

public class LineageAnalysisResult {
    private final List<LineageAssetRef> assets = new ArrayList<>();
    private final List<LineageRelationRef> relations = new ArrayList<>();
    private final List<LineageFieldMappingRef> fieldMappings = new ArrayList<>();

    public List<LineageAssetRef> getAssets() {
        return assets;
    }

    public List<LineageRelationRef> getRelations() {
        return relations;
    }

    public List<LineageFieldMappingRef> getFieldMappings() {
        return fieldMappings;
    }
}
