package com.climbtraining.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Enables {@code @Async}; with virtual threads enabled, Boot backs it with a virtual-thread executor. */
@Configuration(proxyBeanMethods = false)
@EnableAsync
public class AsyncConfig {

}
