package com.acme.lab.refund.approval;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/** Módulo de decisão humana de reembolso acima do limite (página + API REST). */
@SpringBootApplication
@EnableConfigurationProperties(ApprovalProperties.class)
public class RefundApprovalApplication {

  public static void main(String[] args) {
    SpringApplication.run(RefundApprovalApplication.class, args);
  }
}
