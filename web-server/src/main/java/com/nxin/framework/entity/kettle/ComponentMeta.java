package com.nxin.framework.entity.kettle;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ETL 组件元数据主表
 */
@Data
@TableName("kettle_component_meta")
public class ComponentMeta implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 组件类型标识，如 TableInputMeta */
    private String componentType;

    /** 组件显示名称 */
    private String name;

    /** 所属分类 key */
    private String category;

    /** 所属分类显示名称 */
    private String categoryName;

    /** 图标 */
    private String icon;

    /** 组件描述 */
    private String description;

    /** shell 类型：transform / job */
    private String shellType;

    /** 最大输入端口数 */
    private Integer maxInput;

    /** 最大输出端口数 */
    private Integer maxOutput;

    /** 是否支持错误端口 */
    private Boolean hasErrorPort;

    /** 前置组件依赖约束，JSON数组 */
    private String prerequisites;

    /** mxGraph form JSON Schema/结构描述 */
    private String formSchema;

    /** form schema 版本 */
    private Integer formSchemaVersion;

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
