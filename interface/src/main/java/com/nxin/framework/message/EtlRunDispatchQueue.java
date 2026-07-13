package com.nxin.framework.message;

import java.time.Duration;
import java.util.List;

public interface EtlRunDispatchQueue {
    void publish(EtlRunDispatchMessage message);

    List<EtlRunDispatchMessage> poll(String workerId, int limit);

    default List<EtlRunDispatchMessage> claimStale(String workerId, Duration idleTime, int limit) {
        return List.of();
    }

    void ack(EtlRunDispatchMessage message);

    void retry(EtlRunDispatchMessage message, String reason);

    void deadLetter(EtlRunDispatchMessage message, String reason);
}
