package com.nxin.framework.controller.task;

import com.nxin.framework.request.WorkerHeartbeatReq;
import com.nxin.framework.service.task.EtlRunService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EtlRunHeartbeatController {
    private final EtlRunService etlRunService;

    public EtlRunHeartbeatController(EtlRunService etlRunService) {
        this.etlRunService = etlRunService;
    }

    @PostMapping("/worker/heartbeat")
    public ResponseEntity<Void> heartbeat(@RequestBody WorkerHeartbeatReq req) {
        if (req == null || req.getEtlRunId() == null) {
            return ResponseEntity.badRequest().build();
        }
        etlRunService.heartbeat(req.getEtlRunId(), req.getWorkerId(), req.getInstanceId());
        return ResponseEntity.ok().build();
    }
}
