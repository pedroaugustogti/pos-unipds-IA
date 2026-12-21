package com.acme.lab.inbox.obs;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
@Configuration
@ConditionalOnProperty(prefix = "acme.obs", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ObsJdbcConfiguration {

  @Bean
  @Qualifier("obsDataSource")
  DataSource obsDataSource(ObsProperties obs) {
    com.zaxxer.hikari.HikariDataSource ds = new com.zaxxer.hikari.HikariDataSource();
    ds.setJdbcUrl(obs.url());
    ds.setUsername(obs.username());
    ds.setPassword(obs.password());
    ds.setMaximumPoolSize(4);
    return ds;
  }

  @Bean
  @Qualifier("obsJdbcTemplate")
  JdbcTemplate obsJdbcTemplate(@Qualifier("obsDataSource") DataSource dataSource) {
    return new JdbcTemplate(dataSource);
  }
}