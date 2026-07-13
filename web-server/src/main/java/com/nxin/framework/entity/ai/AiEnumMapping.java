package com.nxin.framework.entity.ai;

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
@TableName("ai_enum_mapping")
public class AiEnumMapping implements Serializable {
    @TableId(value = "id", type = IdType.AUTO)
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
