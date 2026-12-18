package com.acme.lab.inbox.config;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@EnableConfigurationProperties(InboxProperties.class)
@EntityScan(basePackages = "com.acme.lab.inbox.persistence.entity")
@EnableJpaRepositories(basePackages = "com.acme.lab.inbox.persistence")
public class InboxJpaConfiguration {}