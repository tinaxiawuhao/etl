package com.nxin.framework.schedule;

import com.nxin.framework.message.WorkerControlMessage;
import com.nxin.framework.message.WorkerControlQueue;
import com.nxin.framework.message.listener.TopicShutdownListener;
import com.nxin.framework.service.task.WorkerRuntimeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class WorkerControlConsumerSchedule {
    private final WorkerControlQueue workerControlQueue;
    private final WorkerRuntimeService workerRuntimeService;
    private final TopicShutdownListener topicShutdownListener;
    private final int limit;

    public WorkerControlConsumerSchedule(WorkerControlQueue workerControlQueue,
                                         WorkerRuntimeService workerRuntimeService,
                                         TopicShutdownListener topicShutdownListener,
                                         @Value("${worker.control-consumer.limit:20}") int limit) {
        this.workerControlQueue = workerControlQueue;
        this.workerRuntimeService = workerRuntimeService;
        this.topicShutdownListener = topicShutdownListener;
        this.limit = Math.max(1, limit);
    }

    @Scheduled(fixedDelayString = "${worker.control-consumer.fixed-delay-ms:1000}")
    public void consume() {
        List<WorkerControlMessage> messages = workerControlQueue.poll(workerRuntimeService.workerId(), limit);
        for (WorkerControlMessage message : messages) {
            try {
                topicShutdownListener.onMessage(message);
                workerControlQueue.ack(message);
            } catch (Throwable e) {
                log.error(e.getMessage(), e);
            }
        }
    }
}
