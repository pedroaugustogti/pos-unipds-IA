package com.acme.lab.inbox.config;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@Import(InboxPrimaryDataSourceConfiguration.class)
@EnableConfigurationProperties(InboxProperties.class)
@EntityScan(basePackages = "com.acme.lab.inbox.persistence.entity")
@EnableJpaRepositories(basePackages = "com.acme.lab.inbox.persistence")
public class InboxJpaConfiguration {}