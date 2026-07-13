package com.nxin.framework.service.kettle.options;

import com.nxin.framework.dto.kettle.KettleOptionItem;

import java.util.List;

public interface KettleOptionProvider {
    String key();

    List<KettleOptionItem> options();
}
