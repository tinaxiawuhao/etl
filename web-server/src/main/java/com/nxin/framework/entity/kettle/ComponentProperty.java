package com.nxin.framework.entity.kettle;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ETL 组件属性元数据表
 */
@Data
@TableName("kettle_component_property")
public class ComponentProperty implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联的组件 ID */
    private Long componentId;

    /** 父属性 ID（用于数组子字段） */
    private Long parentId;

    /** 字段名 */
    private String fieldName;

    /** 显示名称 */
    private String displayName;

    /** 字段类型：string/number/boolean/select/datasource/array 等 */
    private String fieldType;

    /** 是否必填 */
    private Boolean required;

    /** 默认值 */
    private String defaultValue;

    /** 选项列表（JSON） */
    private String options;

    /** 选项来源：static / api */
    private String optionsSource;

    /** 引用类型：datasource / table / field 等 */
    private String refType;

    /** 约束条件（JSON） */
    private String constraints;

    /** 属性描述 */
    private String description;

    /** 属性在 mxGraph form JSON 中的位置，如 $.datasource */
    private String formJsonPath;

    /** 给 AI 参考的 form 示例值 */
    private String formValueExample;

    /** 排序 */
    private Integer sortOrder;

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
