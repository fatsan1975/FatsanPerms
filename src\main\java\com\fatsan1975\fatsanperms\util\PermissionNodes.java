package com.fatsan1975.fatsanperms.util;

import java.util.Locale;
import java.util.regex.Pattern;

public final class PermissionNodes {
  private static final Pattern EXACT_NODE =
      Pattern.compile("^[a-z0-9_-]+(?:\\.[a-z0-9_-]+)*$");
  private static final Pattern WILDCARD_NODE =
      Pattern.compile("^[a-z0-9_-]+(?:\\.[a-z0-9_-]+)*\\.\\*$");

  private PermissionNodes() {}

  public static String normalizeNode(final String rawNode) {
    return rawNode == null ? "" : rawNode.trim().toLowerCase(Locale.ROOT);
  }

  public static String normalizeWorld(final String worldName) {
    if (worldName == null) {
      return null;
    }
    final String normalized = worldName.trim().toLowerCase(Locale.ROOT);
    return normalized.isEmpty() ? null : normalized;
  }

  public static boolean isValidPattern(final String rawNode) {
    final String node = normalizeNode(rawNode);
    return node.equals("*") || EXACT_NODE.matcher(node).matches() || WILDCARD_NODE.matcher(node).matches();
  }

  public static boolean isExactNode(final String rawNode) {
    return EXACT_NODE.matcher(normalizeNode(rawNode)).matches();
  }

  public static boolean isWildcardNode(final String rawNode) {
    final String node = normalizeNode(rawNode);
    return node.equals("*") || WILDCARD_NODE.matcher(node).matches();
  }

  public static boolean matches(final String rawPattern, final String rawPermission) {
    final String pattern = normalizeNode(rawPattern);
    final String permission = normalizeNode(rawPermission);
    if (pattern.equals("*")) {
      return true;
    }
    if (pattern.equals(permission)) {
      return true;
    }
    if (!pattern.endsWith(".*")) {
      return false;
    }
    final String prefix = pattern.substring(0, pattern.length() - 2);
    return permission.startsWith(prefix + ".");
  }

  public static int literalSegmentCount(final String rawPattern) {
    final String pattern = normalizeNode(rawPattern);
    if (pattern.equals("*")) {
      return 0;
    }
    if (pattern.endsWith(".*")) {
      return pattern.substring(0, pattern.length() - 2).split("\\.").length;
    }
    return pattern.split("\\.").length;
  }

  public static int literalLength(final String rawPattern) {
    final String pattern = normalizeNode(rawPattern);
    if (pattern.equals("*")) {
      return 0;
    }
    return pattern.endsWith(".*") ? pattern.length() - 2 : pattern.length();
  }
}
