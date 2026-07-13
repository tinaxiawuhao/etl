package com.nxin.framework.event;

import com.nxin.framework.entity.kettle.RunningProcess;
import org.pentaho.di.job.Job;
import org.pentaho.di.job.JobConfiguration;
import org.springframework.context.ApplicationEvent;

public class JobExecuteEvent extends ApplicationEvent {
    private String destination;
    private Job job;
    private JobConfiguration jobConfiguration;

    public JobExecuteEvent(String destination, RunningProcess runningProcess, Job job, JobConfiguration jobConfiguration) {
        super(runningProcess);
        this.destination = destination;
        this.job = job;
        this.jobConfiguration = jobConfiguration;
    }

    public String getDestination() {
        return destination;
    }

    public void setDestination(String destination) {
        this.destination = destination;
    }

    public Job getJob() {
        return job;
    }

    public void setJob(Job job) {
        this.job = job;
    }

    public JobConfiguration getJobConfiguration() {
        return jobConfiguration;
    }

    public void setJobConfiguration(JobConfiguration jobConfiguration) {
        this.jobConfiguration = jobConfiguration;
    }
}
