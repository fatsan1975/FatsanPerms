package com.fatsan1975.fatsanperms.storage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

public final class AtomicFileWriter {
  public void write(final Path targetPath, final String content) throws IOException {
    Files.createDirectories(targetPath.getParent());
    final Path tempPath = targetPath.resolveSibling(targetPath.getFileName() + ".tmp");
    Files.writeString(
        tempPath,
        content,
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE,
        StandardOpenOption.TRUNCATE_EXISTING,
        StandardOpenOption.WRITE);

    try {
      Files.move(
          tempPath,
          targetPath,
          StandardCopyOption.REPLACE_EXISTING,
          StandardCopyOption.ATOMIC_MOVE);
    } catch (final AtomicMoveNotSupportedException ignored) {
      Files.move(tempPath, targetPath, StandardCopyOption.REPLACE_EXISTING);
    }
  }
}
