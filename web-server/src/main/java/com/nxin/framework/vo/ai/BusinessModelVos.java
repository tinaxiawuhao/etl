package com.nxin.framework.vo.ai;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class BusinessModelVos {
    private BusinessModelVos() {
    }

    @Data
    public static class Synonym {
        private Long id;
        private Long datasourceId;
        private Long tableMetadataId;
        private Long fieldMetadataId;
        private String tableName;
        private String columnName;
        private String synonym;
        private String sourceType;
        private LocalDateTime createTime;
        private LocalDateTime modifyTime;
    }

    @Data
    public static class EnumMapping {
        private Long id;
        private Long datasourceId;
        private Long tableMetadataId;
        private Long fieldMetadataId;
        private String tableName;
        private String columnName;
        private String enumValue;
        private String enumLabel;
        private String businessMeaning;
        private String sourceType;
        private LocalDateTime createTime;
        private LocalDateTime modifyTime;
    }

    @Data
    public static class Association {
        private Long id;
        private Long datasourceId;
        private Long sourceTableMetadataId;
        private Long sourceFieldMetadataId;
        private Long targetTableMetadataId;
        private Long targetFieldMetadataId;
        private String sourceTableName;
        private String sourceFieldName;
        private String targetTableName;
        private String targetFieldName;
        private String joinType;
        private String associationType;
        private BigDecimal confidence;
        private String confidenceLevel;
        private String sourceType;
        private String description;
        private LocalDateTime createTime;
        private LocalDateTime modifyTime;
    }

    @Data
    public static class AssociationDiscovery {
        private Long datasourceId;
        private Long sourceTableMetadataId;
        private Long sourceFieldMetadataId;
        private String sourceTableName;
        private String sourceFieldName;
        private Long targetTableMetadataId;
        private Long targetFieldMetadataId;
        private String targetTableName;
        private String targetFieldName;
        private String joinType;
        private String associationType;
        private BigDecimal confidence;
        private String confidenceLevel;
        private String sourceType;
        private String description;
    }
}
