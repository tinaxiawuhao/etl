package com.nxin.framework.message;

import java.util.List;

public interface WorkerControlQueue {
    void publish(WorkerControlMessage message);

    List<WorkerControlMessage> poll(String workerId, int limit);

    void ack(WorkerControlMessage message);
}
