package com.fatsan1975.fatsanperms.platform;

@FunctionalInterface
public interface TaskHandle {
  void cancel();

  TaskHandle NO_OP = () -> {};
}
