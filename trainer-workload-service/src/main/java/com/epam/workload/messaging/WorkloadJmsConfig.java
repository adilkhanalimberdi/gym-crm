package com.epam.workload.messaging;

import com.epam.workload.dto.TrainerWorkloadRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.jms.ConnectionFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.annotation.EnableJms;
import org.springframework.jms.config.DefaultJmsListenerContainerFactory;
import org.springframework.jms.support.converter.MappingJackson2MessageConverter;
import org.springframework.jms.support.converter.MessageConverter;
import org.springframework.jms.support.converter.MessageType;

import java.util.Map;

@Slf4j
@Configuration
@EnableJms
public class WorkloadJmsConfig {

    public static final String TYPE_ID_PROPERTY = "_type";
    public static final String WORKLOAD_EVENT_TYPE_ID = "TrainerWorkloadEvent";
    public static final String DLQ_EVENT_TYPE_ID = "DeadLetterWorkloadEvent";

    @Bean
    public MessageConverter jacksonJmsMessageConverter() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);
        converter.setTargetType(MessageType.TEXT);
        converter.setTypeIdPropertyName(TYPE_ID_PROPERTY);
        converter.setTypeIdMappings(Map.of(
                WORKLOAD_EVENT_TYPE_ID, TrainerWorkloadRequest.class,
                DLQ_EVENT_TYPE_ID, DeadLetterMessage.class
        ));
        return converter;
    }

    @Bean
    public DefaultJmsListenerContainerFactory workloadJmsListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter jacksonJmsMessageConverter,
            @Value("${workload.jms.concurrency:1-3}") String concurrency
    ) {
        DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jacksonJmsMessageConverter);
        factory.setConcurrency(concurrency);
        factory.setErrorHandler(throwable ->
                log.error("Unhandled JMS listener error: {}", throwable.getMessage(), throwable)
        );
        return factory;
    }
}
