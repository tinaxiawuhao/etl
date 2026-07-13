package com.nxin.framework.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

public final class BusinessModelDtos {
    private BusinessModelDtos() {
    }

    @Data
    public static class SynonymSaveRequest {
        @NotNull
        private Long datasourceId;
        private Long tableMetadataId;
        private Long fieldMetadataId;
        @NotBlank
        private String tableName;
        @NotBlank
        private String columnName;
        @NotBlank
        private String synonym;
        private String sourceType;
    }

    @Data
    public static class EnumMappingSaveRequest {
        @NotNull
        private Long datasourceId;
        private Long tableMetadataId;
        private Long fieldMetadataId;
        @NotBlank
        private String tableName;
        @NotBlank
        private String columnName;
        @NotBlank
        private String enumValue;
        @NotBlank
        private String enumLabel;
        private String businessMeaning;
        private String sourceType;
    }

    @Data
    public static class AssociationSaveRequest {
        @NotNull
        private Long datasourceId;
        private Long sourceTableMetadataId;
        private Long sourceFieldMetadataId;
        private Long targetTableMetadataId;
        private Long targetFieldMetadataId;
        @NotBlank
        private String sourceTableName;
        @NotBlank
        private String sourceFieldName;
        @NotBlank
        private String targetTableName;
        @NotBlank
        private String targetFieldName;
        private String joinType;
        @NotBlank
        private String associationType;
        private BigDecimal confidence;
        private String confidenceLevel;
        private String sourceType;
        private String description;
    }
}
