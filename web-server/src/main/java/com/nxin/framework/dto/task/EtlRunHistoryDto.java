package com.nxin.framework.dto.task;

import com.nxin.framework.dto.CrudDto;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
public class EtlRunHistoryDto extends CrudDto {
    private Long shellPublishId;
    private String beginTime;
    private String endTime;
}
