package com.nxin.framework.dto.kettle;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ShellContentSaveRequest {
    @NotNull
    private Long id;
    @NotBlank
    private String content;
    @NotNull
    private Integer version;
}
