package com.nguyencongnhat.fincore.outbox.infrastructure.scheduling;

import com.nguyencongnhat.fincore.outbox.application.OutboxProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableConfigurationProperties(OutboxProperties.class)
class OutboxSchedulingConfig {}
