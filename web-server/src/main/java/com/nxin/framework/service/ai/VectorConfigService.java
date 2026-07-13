package com.nxin.framework.service.ai;

import com.nxin.framework.config.AiVectorProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class VectorConfigService {

    private static final String TABLE_COLLECTION = "table";
    private static final String FIELD_COLLECTION = "field";

    @Autowired
    private AiVectorProperties properties;
    @Autowired
    private SysConfigService sysConfigService;

    public int batchSize() {
        return parseIntOr(sysConfigService.get("ai.vector.batch-size"), properties.getBatchSize());
    }

    public int tableRecallTopK() {
        return parseIntOr(sysConfigService.get("ai.vector.table-recall-top-k"), properties.getTableRecallTopK());
    }

    public String tableCollection() {
        return TABLE_COLLECTION;
    }

    public String fieldCollection() {
        return FIELD_COLLECTION;
    }

    private int parseIntOr(String value, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }
}
