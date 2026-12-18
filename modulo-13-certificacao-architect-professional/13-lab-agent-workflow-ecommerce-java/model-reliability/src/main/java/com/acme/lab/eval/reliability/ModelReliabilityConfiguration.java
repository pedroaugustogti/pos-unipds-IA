package com.acme.lab.eval.reliability;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@ComponentScan(basePackageClasses = ModelReliabilityStore.class)
public class ModelReliabilityConfiguration {}