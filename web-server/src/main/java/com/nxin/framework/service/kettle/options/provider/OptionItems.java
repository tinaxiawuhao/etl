package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;

final class OptionItems {
    private OptionItems() {
    }

    /**
     * 构造 option 工厂方法。所有 Provider 必须为每个 option 显式提供中文业务描述，
     * 不允许再使用 code=label 的快捷方式，以保证 AI 解释和国际化时有人话可读。
     */
    static KettleOptionItem of(String label, Object value, String description) {
        return new KettleOptionItem(label, value, description);
    }
}
