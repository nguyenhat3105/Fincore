package com.nguyencongnhat.fincore.shared.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration(proxyBeanMethods = false)
public class KafkaInfrastructureConfig {

    public static final String DOMAIN_EVENTS_TOPIC = "fincore.domain-events";
    public static final String DOMAIN_EVENTS_DLQ_TOPIC = "fincore.domain-events.dlq";
    public static final String TRANSFER_EVENTS_TOPIC = "fincore.transfer-events.v1";
    public static final String TRANSFER_EVENTS_DLQ_TOPIC = "fincore.transfer-events.v1.dlq";
    public static final String SETTLEMENT_EVENTS_TOPIC = "fincore.settlement-events.v1";
    public static final String SETTLEMENT_EVENTS_DLQ_TOPIC = "fincore.settlement-events.v1.dlq";

    @Bean
    NewTopic domainEventsTopic() {
        return TopicBuilder.name(DOMAIN_EVENTS_TOPIC).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic domainEventsDeadLetterTopic() {
        return TopicBuilder.name(DOMAIN_EVENTS_DLQ_TOPIC).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic transferEventsTopic() {
        return TopicBuilder.name(TRANSFER_EVENTS_TOPIC).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic transferEventsDeadLetterTopic() {
        return TopicBuilder.name(TRANSFER_EVENTS_DLQ_TOPIC).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic settlementEventsTopic() {
        return TopicBuilder.name(SETTLEMENT_EVENTS_TOPIC).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic settlementEventsDeadLetterTopic() {
        return TopicBuilder.name(SETTLEMENT_EVENTS_DLQ_TOPIC).partitions(3).replicas(1).build();
    }
}
