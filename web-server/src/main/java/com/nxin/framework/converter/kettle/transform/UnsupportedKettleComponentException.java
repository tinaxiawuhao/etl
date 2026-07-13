package com.nxin.framework.converter.kettle.transform;

public class UnsupportedKettleComponentException extends RuntimeException {

    public UnsupportedKettleComponentException(String style) {
        super("Unsupported kettle transform component style: " + style);
    }
}
