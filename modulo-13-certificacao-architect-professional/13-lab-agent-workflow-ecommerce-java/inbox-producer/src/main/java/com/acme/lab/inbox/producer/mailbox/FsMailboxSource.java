package com.acme.lab.inbox.producer.mailbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/** Paridade {@code fs-inbox-source.mjs} — pool local {@code data/inbox/*.eml}. */
@Component
public class FsMailboxSource {

  public record PendingMessage(String sourceKvId, String subject, byte[] raw) {}

  public List<PendingMessage> listPending(Path inboxDir) throws IOException {
    if (!Files.isDirectory(inboxDir)) {
      return List.of();
    }
    List<PendingMessage> out = new ArrayList<>();
    try (var stream = Files.list(inboxDir)) {
      stream
          .filter(p -> p.toString().endsWith(".eml"))
          .sorted(Comparator.comparing(p -> p.getFileName().toString()))
          .forEach(
              path -> {
                try {
                  String file = path.getFileName().toString();
                  out.add(
                      new PendingMessage(
                          "fs:" + file,
                          file,
                          Files.readAllBytes(path)));
                } catch (IOException e) {
                  throw new IllegalStateException("read " + path, e);
                }
              });
    }
    return out;
  }
}