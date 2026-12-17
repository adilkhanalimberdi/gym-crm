package com.epam.gymcrm.workload;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "${workload.service.name:trainer-workload-service}",
        configuration = WorkloadFeignConfig.class
)
public interface TrainerWorkloadFeignClient {

    @PostMapping("/api/v1/workloads")
    void updateWorkload(@RequestBody TrainerWorkloadRequest request);
}
