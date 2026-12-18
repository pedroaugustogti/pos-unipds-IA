package com.acme.lab;

import com.acme.lab.caseflow.CaseflowConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication(scanBasePackages = {"com.acme.lab.cli", "com.acme.lab.eval"})
@Import(CaseflowConfiguration.class)
public class LabApplication {

  public static void main(String[] args) {
    SpringApplication.run(LabApplication.class, args);
  }
}