package com.nxin.framework.dto.kettle;

import com.nxin.framework.dto.CrudDto;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

@EqualsAndHashCode(callSuper = true)
@Data
public class ShellPublishDto extends CrudDto {

    private String name;
    /**
     * @deprecated 历史预留字段，当前发布链路不再使用。
     */
    @Deprecated
    private String businessId;
    private String description;
    private String reference;
    private String prod;
    private String content;
    private String streaming;
    private String taskId;
    private Long shellId;
    private Date deployTime;
    private String cron;
    private Integer misfire;
}
