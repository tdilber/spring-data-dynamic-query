package com.beyt.jdq.jpa.query.rule.aggregate;

import java.io.Serializable;

/**
 * Enum representing different types of aggregate functions
 * Used in SELECT and HAVING clauses with syntax: [AggregateType]field.path
 * Example: [Count]user.address.city, [Sum]order.total, [Avg]product.price
 */
public enum AggregateType implements Serializable {
    COUNT("Count", "Counts the number of results"),
    COUNT_DISTINCT("CountDistinct", "Counts the number of unique results"),
    SUM("Sum", "Calculates the sum of a numeric field"),
    AVG("Avg", "Calculates the average of a numeric field"),
    MAX("Max", "Finds the maximum value"),
    MIN("Min", "Finds the minimum value");

    private final String prefix;
    private final String description;

    AggregateType(String prefix, String description) {
        this.prefix = prefix;
        this.description = description;
    }

    public String getPrefix() {
        return prefix;
    }

    public String getDescription() {
        return description;
    }

    /**
     * Parse aggregate type from field path
     * @param fieldPath Field path that might contain aggregate prefix like [Count]field.name
     * @return AggregateType if found, null otherwise
     */
    public static AggregateType fromFieldPath(String fieldPath) {
        if (fieldPath == null || !fieldPath.trim().startsWith("[")) {
            return null;
        }

        fieldPath = fieldPath.trim();
        
        int endBracket = fieldPath.indexOf(']');
        if (endBracket == -1) {
            return null;
        }
        
        String prefix = fieldPath.substring(1, endBracket);
        
        for (AggregateType type : values()) {
            if (type.prefix.equalsIgnoreCase(prefix)) {
                return type;
            }
        }
        
        return null;
    }

    /**
     * @param fieldPath field path to check
     * @return true if the field path starts with an aggregate prefix like [Count]
     */
    public static boolean isAggregate(String fieldPath) {
        return fieldPath != null && fieldPath.trim().startsWith("[");
    }

    /**
     * Parse aggregate type from a field path that is known to carry an aggregate prefix.
     * Unlike {@link #fromFieldPath(String)} this fails loudly for unknown or malformed prefixes.
     *
     * @param fieldPath Field path like [Count]field.name
     * @return AggregateType, never null
     * @throws IllegalArgumentException if the prefix is not one of the supported aggregate functions
     */
    public static AggregateType parse(String fieldPath) {
        AggregateType type = fromFieldPath(fieldPath);
        if (type == null) {
            StringBuilder supported = new StringBuilder();
            for (AggregateType value : values()) {
                supported.append(supported.length() == 0 ? "" : ", ").append('[').append(value.prefix).append(']');
            }
            throw new IllegalArgumentException("Unknown aggregate function in '" + fieldPath + "'. Supported: " + supported);
        }
        return type;
    }

    /**
     * Put a join path prefix in front of the field of an aggregate expression.
     * Example: ("[Count]id", "department.") returns "[Count]department.id".
     * Plain field paths are simply prefixed.
     *
     * @param fieldPath  field path with or without aggregate prefix
     * @param pathPrefix join path prefix ending with a join separator, may be empty
     * @return prefixed field path
     */
    public static String withPathPrefix(String fieldPath, String pathPrefix) {
        if (!isAggregate(fieldPath) || fieldPath.indexOf(']') == -1) {
            return pathPrefix + fieldPath;
        }
        String trimmed = fieldPath.trim();
        int endBracket = trimmed.indexOf(']');
        return trimmed.substring(0, endBracket + 1) + pathPrefix + trimmed.substring(endBracket + 1).trim();
    }

    /**
     * Extract actual field path without aggregate prefix
     * @param fieldPath Field path like [Count]field.name
     * @return field.name
     */
    public static String extractFieldPath(String fieldPath) {
        if (fieldPath == null || !fieldPath.trim().startsWith("[")) {
            return fieldPath;
        }
        fieldPath = fieldPath.trim();
        
        int endBracket = fieldPath.indexOf(']');
        if (endBracket == -1) {
            return fieldPath;
        }
        
        return fieldPath.substring(endBracket + 1).trim();
    }
}

