package com.acme.ecommerce.mcp;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.lab.email.delivery.EmailDeliveryConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@SpringBootApplication
@EnableConfigurationProperties({AcmeMcpProperties.class, com.acme.ecommerce.mcp.refund.approval.RefundApprovalProperties.class})
@EntityScan(
    basePackages = {
      "com.acme.ecommerce.mcp.purchase.entity",
      "com.acme.ecommerce.mcp.payments.entity"
    })
@EnableTransactionManagement
@org.springframework.scheduling.annotation.EnableScheduling
@Import(EmailDeliveryConfiguration.class)
public class EcommerceMcpApplication {

  public static void main(String[] args) {
    SpringApplication.run(EcommerceMcpApplication.class, args);
  }
}
