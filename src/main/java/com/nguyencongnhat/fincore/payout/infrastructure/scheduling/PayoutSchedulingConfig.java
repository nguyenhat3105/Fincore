package com.nguyencongnhat.fincore.payout.infrastructure.scheduling;

import com.nguyencongnhat.fincore.payout.application.PayoutProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PayoutProperties.class)
class PayoutSchedulingConfig {}
