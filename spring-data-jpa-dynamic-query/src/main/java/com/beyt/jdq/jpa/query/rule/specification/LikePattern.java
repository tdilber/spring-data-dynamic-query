package com.beyt.jdq.jpa.query.rule.specification;

/**
 * Builds LIKE patterns for the text operators (CONTAIN, DOES_NOT_CONTAIN, START_WITH, END_WITH).
 * <p>
 * The searched text is taken literally: the LIKE wildcards {@code %} and {@code _} and the escape character itself
 * are escaped, so a user who searches for "100%" or "user_name" finds exactly that text. The escape character is the
 * backslash, the same one Spring Data JPA uses for its derived Containing / StartingWith / EndingWith queries.
 */
public final class LikePattern {

    public static final char ESCAPE = '\\';

    private LikePattern() {
    }

    public static String contains(Object value) {
        return "%" + escape(value) + "%";
    }

    public static String startsWith(Object value) {
        return escape(value) + "%";
    }

    public static String endsWith(Object value) {
        return "%" + escape(value);
    }

    public static String escape(Object value) {
        String text = String.valueOf(value);
        StringBuilder escaped = new StringBuilder(text.length() + 8);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ESCAPE || c == '%' || c == '_') {
                escaped.append(ESCAPE);
            }
            escaped.append(c);
        }
        return escaped.toString();
    }
}
