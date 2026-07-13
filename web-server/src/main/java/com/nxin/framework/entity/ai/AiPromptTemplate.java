package com.nxin.framework.entity.ai;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI 提示词模板（静态部分按 code 拆行、带版本管理）
 */
@Data
@TableName("ai_prompt_template")
public class AiPromptTemplate implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 模板编码：system_role / mxgraph_format / output_requirements */
    private String code;

    /** 版本号，同一 code 可多版本共存 */
    private Integer version;

    /** 显示名称 */
    private String name;

    /** 模板内容 */
    private String content;

    /** 在 system prompt 中的拼接顺序 */
    private Integer sortOrder;

    /** 状态：1=生效, 0=历史 */
    private String status;

    /** 版本变更说明 */
    private String changeNote;

    @TableField(fill = FieldFill.INSERT)
    private String creator;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String modifier;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime modifyTime;
}
