package com.nxin.framework.entity.ai;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("ai_table_association")
public class AiTableAssociation implements Serializable {
    @TableId(value = "id", type = IdType.AUTO)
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
    private String status;
    @TableField(fill = FieldFill.INSERT)
    private String creator;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String modifier;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime modifyTime;
    @Version
    private Integer version;
}
