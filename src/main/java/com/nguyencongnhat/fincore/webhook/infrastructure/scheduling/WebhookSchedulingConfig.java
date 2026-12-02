package com.nguyencongnhat.fincore.webhook.infrastructure.scheduling;

import com.nguyencongnhat.fincore.webhook.application.WebhookProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(WebhookProperties.class)
class WebhookSchedulingConfig {}
