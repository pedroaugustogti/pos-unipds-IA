package com.acme.lab.inbox.consumer.kafka;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

public record InboxQueueDlqMessage(
    @JsonProperty("emailId") UUID emailId,
    @JsonProperty("error") String error,
    @JsonProperty("retries") int retries) {}