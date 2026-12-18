package com.acme.lab.caseflow;

import com.acme.lab.AgentCoreConfiguration;
import com.acme.lab.eval.reliability.ModelReliabilityConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@Import({AgentCoreConfiguration.class, ModelReliabilityConfiguration.class})
@ComponentScan(basePackages = "com.acme.lab.caseflow")
public class CaseflowConfiguration {}