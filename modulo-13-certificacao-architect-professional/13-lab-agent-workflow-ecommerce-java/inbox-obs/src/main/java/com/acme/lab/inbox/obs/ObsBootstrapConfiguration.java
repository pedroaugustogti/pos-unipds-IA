package com.acme.lab.inbox.obs;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ObsProperties.class)
public class ObsBootstrapConfiguration {}