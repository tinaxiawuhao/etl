package com.nxin.framework.converter.kettle;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ConvertFactory {
    private static final Map<String, Object> variable = new ConcurrentHashMap<>();

    public static Map<String, Object> getVariable() {
        return variable;
    }
}
