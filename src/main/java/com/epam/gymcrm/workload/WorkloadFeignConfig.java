package com.epam.gymcrm.workload;

import com.epam.gymcrm.web.logging.TransactionId;
import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;

public class WorkloadFeignConfig {

    @Bean
    public RequestInterceptor workloadRequestInterceptor(ServiceJwtProvider jwtProvider) {
        return template -> {
            template.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.generateToken());
            String transactionId = TransactionId.current();
            if (transactionId != null && !transactionId.isBlank()) {
                template.header(TransactionId.HEADER, transactionId);
            }
        };
    }
}
