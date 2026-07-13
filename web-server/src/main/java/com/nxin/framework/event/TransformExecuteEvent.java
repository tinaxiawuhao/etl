package com.nxin.framework.event;

import com.nxin.framework.entity.kettle.RunningProcess;
import org.pentaho.di.trans.Trans;
import org.pentaho.di.trans.TransConfiguration;
import org.springframework.context.ApplicationEvent;

public class TransformExecuteEvent extends ApplicationEvent {
    private String destination;
    private Trans trans;
    private TransConfiguration transConfiguration;

    public TransformExecuteEvent(String destination, RunningProcess runningProcess, Trans trans, TransConfiguration transConfiguration) {
        super(runningProcess);
        this.destination = destination;
        this.trans = trans;
        this.transConfiguration = transConfiguration;
    }

    public String getDestination() {
        return destination;
    }

    public void setDestination(String destination) {
        this.destination = destination;
    }

    public Trans getTrans() {
        return trans;
    }

    public void setTrans(Trans trans) {
        this.trans = trans;
    }

    public TransConfiguration getTransConfiguration() {
        return transConfiguration;
    }

    public void setTransConfiguration(TransConfiguration transConfiguration) {
        this.transConfiguration = transConfiguration;
    }
}
