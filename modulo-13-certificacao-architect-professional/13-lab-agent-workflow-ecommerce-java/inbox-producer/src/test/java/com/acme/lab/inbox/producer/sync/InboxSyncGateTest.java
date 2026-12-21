package com.acme.lab.inbox.producer.sync;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class InboxSyncGateTest {

  @Test
  void concurrentVirtualThreadsShareSingleFlight() throws Exception {
    InboxSyncGate gate = new InboxSyncGate();
    AtomicInteger runs = new AtomicInteger();
    CountDownLatch started = new CountDownLatch(1);

    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      var first =
          executor.submit(
              () ->
                  gate.runExclusive(
                      () -> {
                        runs.incrementAndGet();
                        started.countDown();
                        Thread.sleep(200);
                        return "a";
                      }));
      assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();

      var second =
          executor.submit(
              () ->
                  gate.runExclusive(
                      () -> {
                        runs.incrementAndGet();
                        return "b";
                      }));

      assertThat(first.get(5, TimeUnit.SECONDS)).isEqualTo("a");
      assertThat(second.get(5, TimeUnit.SECONDS)).isEqualTo("a");
    }

    assertThat(runs.get()).isEqualTo(1);
  }
}