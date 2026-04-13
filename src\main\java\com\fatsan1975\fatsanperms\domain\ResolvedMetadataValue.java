package com.fatsan1975.fatsanperms.domain;

public record ResolvedMetadataValue(
    String key,
    String value,
    String world,
    PermissionSourceType sourceType,
    String sourceName,
    int groupWeight,
    int groupDepth) {
  public boolean isWorldSpecific() {
    return world != null;
  }
}
