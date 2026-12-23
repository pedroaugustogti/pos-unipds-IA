package com.acme.lab.inbox.config;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@Import(InboxPrimaryDataSourceConfiguration.class)
@EnableConfigurationProperties(InboxProperties.class)
@EntityScan(basePackages = "com.acme.lab.inbox.persistence.entity")
@ComponentScan(basePackages = "com.acme.lab.inbox.persistence")
public class InboxJpaConfiguration {}
