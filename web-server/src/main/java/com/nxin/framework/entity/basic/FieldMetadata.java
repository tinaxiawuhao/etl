package com.nxin.framework.entity.basic;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("basic_field_metadata")
public class FieldMetadata implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long tableMetadataId;
    private String fieldName;
    private String fieldComment;
    private String fieldType;
    private Integer dataType;
    private Integer columnSize;
    private Integer decimalDigits;
    private Boolean nullable;
    private Integer ordinalPosition;
    private Boolean primaryKey;
    private Boolean foreignKey;
    private String foreignTableName;
    private String foreignFieldName;
    private String indexName;
    private String indexType;
    private Boolean uniqueIndex;
    private String status;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT)
    private String creator;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String modifier;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime modifyTime;
    @Version
    private Integer version;
}
