package com.fatsan1975.fatsanperms.domain;

import com.fatsan1975.fatsanperms.util.PermissionNodes;

public record ResolvedRule(
    String node,
    boolean value,
    String world,
    PermissionSourceType sourceType,
    String sourceName,
    int groupWeight,
    int groupDepth) {
  public boolean isWorldSpecific() {
    return world != null;
  }

  public boolean isExact() {
    return PermissionNodes.isExactNode(node);
  }

  public boolean matches(final String permission) {
    return PermissionNodes.matches(node, permission);
  }

  public int literalSegmentCount() {
    return PermissionNodes.literalSegmentCount(node);
  }

  public int literalLength() {
    return PermissionNodes.literalLength(node);
  }
}
