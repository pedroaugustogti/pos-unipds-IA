package com.acme.ecommerce.mcp;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@SpringBootApplication
@EnableConfigurationProperties(AcmeMcpProperties.class)
@EnableJpaRepositories(basePackages = "com.acme.ecommerce.mcp.persistence")
@EnableTransactionManagement
public class EcommerceMcpApplication {

  public static void main(String[] args) {
    SpringApplication.run(EcommerceMcpApplication.class, args);
  }
}