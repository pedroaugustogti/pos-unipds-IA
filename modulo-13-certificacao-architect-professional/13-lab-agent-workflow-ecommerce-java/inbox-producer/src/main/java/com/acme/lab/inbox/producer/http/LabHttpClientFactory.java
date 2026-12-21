package com.acme.lab.inbox.producer.http;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class LabHttpClientFactory {

  public HttpClient create(Duration connectTimeout) {
    HttpClient.Builder builder = HttpClient.newBuilder().connectTimeout(connectTimeout);
    LabCorporateSsl.sslContext().ifPresent(builder::sslContext);
    return builder.build();
  }
}