package com.acme.lab.inbox.consumer.config;

import com.acme.lab.caseflow.CaseflowConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@Import(CaseflowConfiguration.class)
public class InboxCaseflowConfiguration {}