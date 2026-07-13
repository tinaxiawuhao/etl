package com.nxin.framework.converter.kettle.job;

public class UnsupportedJobComponentException extends RuntimeException {

    public UnsupportedJobComponentException(String style) {
        super("Unsupported job component style: " + style);
    }
}
