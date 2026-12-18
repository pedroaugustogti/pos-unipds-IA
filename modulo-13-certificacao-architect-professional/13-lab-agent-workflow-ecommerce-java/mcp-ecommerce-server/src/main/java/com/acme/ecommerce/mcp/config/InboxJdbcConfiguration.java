package com.acme.ecommerce.mcp.config;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class InboxJdbcConfiguration {

  @Bean
  @Qualifier("inbox")
  DataSource inboxDataSource(AcmeMcpProperties properties) {
    AcmeMcpProperties.InboxJdbc inbox = properties.inbox();
    return DataSourceBuilder.create()
        .url(inbox.jdbcUrl())
        .username(inbox.username())
        .password(inbox.password())
        .build();
  }

  @Bean
  @Qualifier("inbox")
  JdbcTemplate inboxJdbcTemplate(@Qualifier("inbox") DataSource inboxDataSource) {
    return new JdbcTemplate(inboxDataSource);
  }
}