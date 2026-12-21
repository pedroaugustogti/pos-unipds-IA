package com.acme.lab.inbox.producer.http;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Optional;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Trust store Windows-ROOT (proxy/CA corporativa); paridade {@code -Djavax.net.ssl.trustStoreType=Windows-ROOT}. */
public final class LabCorporateSsl {

  private static final Logger log = LoggerFactory.getLogger(LabCorporateSsl.class);
  private static final String WINDOWS_ROOT = "Windows-ROOT";
  private static volatile boolean defaultInstalled;

  private LabCorporateSsl() {}

  /** Uma vez por JVM; chamado no {@code static} do {@link com.acme.lab.inbox.producer.InboxProducerApplication}. */
  public static void installDefaultTrustStore() {
    if (defaultInstalled) {
      return;
    }
    synchronized (LabCorporateSsl.class) {
      if (defaultInstalled) {
        return;
      }
      sslContext()
          .ifPresent(
              ctx -> {
                SSLContext.setDefault(ctx);
                defaultInstalled = true;
                log.info("SSL default trust store: {} (PKIX corporativo)", WINDOWS_ROOT);
              });
    }
  }

  public static Optional<SSLContext> sslContext() {
    if (!isWindows()) {
      return Optional.empty();
    }
    try {
      KeyStore trustStore = KeyStore.getInstance(WINDOWS_ROOT);
      trustStore.load(null, null);
      TrustManagerFactory tmf =
          TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
      tmf.init(trustStore);
      SSLContext ctx = SSLContext.getInstance("TLS");
      ctx.init(null, tmf.getTrustManagers(), null);
      return Optional.of(ctx);
    } catch (GeneralSecurityException | IOException e) {
      log.warn("Windows-ROOT indisponível; usando cacerts do JDK: {}", e.toString());
      return Optional.empty();
    }
  }

  private static boolean isWindows() {
    return System.getProperty("os.name", "").toLowerCase().contains("win");
  }
}