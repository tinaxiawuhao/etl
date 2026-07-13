package com.nxin.framework.entity.kettle;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 组件属性与选项目录的映射表
 */
@Data
@TableName("kettle_property_option_mapping")
public class PropertyOptionMapping implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联 kettle_component_property.id */
    private Long propertyId;

    /** 对应 KettleOptionProvider.key() 返回值，如 merge-join.types */
    private String optionKey;

    /** 状态：1=生效, 0=停用 */
    private String status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT)
    private String creator;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String modifier;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime modifyTime;
}
