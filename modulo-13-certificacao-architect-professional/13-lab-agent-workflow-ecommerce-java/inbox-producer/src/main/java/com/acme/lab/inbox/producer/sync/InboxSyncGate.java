package com.acme.lab.inbox.producer.sync;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Component;

/**
 * Serializa sync KV→DB→Kafka: {@link ReentrantLock} (sem pinning de carrier em virtual threads)
 * e single-flight — callers concorrentes aguardam o mesmo {@link CompletableFuture}.
 */
@Component
public final class InboxSyncGate {

  private final ReentrantLock lock = new ReentrantLock(true);
  private volatile CompletableFuture<?> inFlight;

  public <T> T runExclusive(Callable<T> work) throws Exception {
    CompletableFuture<T> shared = inFlightRef();
    if (shared != null) {
      return await(shared);
    }

    lock.lock();
    try {
      shared = inFlightRef();
      if (shared != null) {
        return await(shared);
      }

      CompletableFuture<T> leader = new CompletableFuture<>();
      inFlight = leader;
      try {
        T result = work.call();
        leader.complete(result);
        return result;
      } catch (Exception e) {
        leader.completeExceptionally(e);
        throw e;
      } catch (Throwable t) {
        leader.completeExceptionally(t);
        throw t;
      } finally {
        if (inFlight == leader) {
          inFlight = null;
        }
      }
    } finally {
      lock.unlock();
    }
  }

  @SuppressWarnings("unchecked")
  private <T> CompletableFuture<T> inFlightRef() {
    return (CompletableFuture<T>) inFlight;
  }

  private static <T> T await(CompletableFuture<T> future) throws Exception {
    try {
      return future.join();
    } catch (CompletionException e) {
      Throwable cause = e.getCause();
      if (cause instanceof Exception ex) {
        throw ex;
      }
      if (cause instanceof Error err) {
        throw err;
      }
      throw e;
    }
  }
}