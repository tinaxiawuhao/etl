package com.nxin.framework.entity.ai;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("ai_ir_audit_record")
public class AiIrAuditRecord implements Serializable {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String requestId;
    private Long sessionId;
    private Long shellId;
    private Long messageId;
    private String toolName;
    private String artifactType;
    private String artifactJson;
    private String status;
    private String traceId;
    private Long parentRecordId;
    @TableField(fill = FieldFill.INSERT)
    private String creator;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String modifier;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime modifyTime;
}
