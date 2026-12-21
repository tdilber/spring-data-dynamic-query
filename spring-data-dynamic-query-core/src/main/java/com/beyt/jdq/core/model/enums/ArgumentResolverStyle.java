package com.beyt.jdq.core.model.enums;

/**
 * How {@code CriteriaList} and {@code DynamicQuery} controller parameters are read from the request parameters.
 *
 * @see com.beyt.jdq.core.annotation.EnableDynamicQueryArgumentResolvers#style()
 */
public enum ArgumentResolverStyle {

    /**
     * The original style, one request parameter per part of a condition:
     * {@code key0=name&operation0=CONTAIN&values0=Ali&orderBy0=age&orderByDirection0=DESC&page=0&pageSize=20}.
     * This is the default; nothing changes for applications that do not choose a style.
     */
    INDEXED,

    /**
     * The compact style, one expression per request parameter:
     * {@code where=name:contains:Ali;age:ge:18&sort=-age&page=0&size=20}.
     * Requests that still send the {@link #INDEXED} parameters are rejected instead of being silently ignored.
     */
    EXPRESSION,

    /**
     * Accepts both styles, decided per request: a request with {@code where}, {@code select}, {@code sort} or
     * {@code size} is read as {@link #EXPRESSION}, every other request exactly as {@link #INDEXED}. A request that
     * mixes the two is rejected. Meant for moving clients from one style to the other.
     */
    BOTH
}
