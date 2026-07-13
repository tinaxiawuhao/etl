package com.nxin.framework.vo.task;

import lombok.Data;

@Data
public class TaskDependencyShellVo {

    private Long id;

    private Long shellId;

    private String name;

    private String category;
}
