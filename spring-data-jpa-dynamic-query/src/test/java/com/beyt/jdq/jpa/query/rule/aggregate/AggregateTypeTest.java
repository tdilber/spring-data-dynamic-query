package com.beyt.jdq.jpa.query.rule.aggregate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AggregateTypeTest {

    @Test
    void fromFieldPathFindsEveryAggregateIgnoringCase() {
        assertEquals(AggregateType.COUNT, AggregateType.fromFieldPath("[Count]id"));
        assertEquals(AggregateType.COUNT_DISTINCT, AggregateType.fromFieldPath("[CountDistinct]address.state"));
        assertEquals(AggregateType.SUM, AggregateType.fromFieldPath("[sum]orders.total"));
        assertEquals(AggregateType.AVG, AggregateType.fromFieldPath("[AVG]age"));
        assertEquals(AggregateType.MAX, AggregateType.fromFieldPath(" [Max]age"));
        assertEquals(AggregateType.MIN, AggregateType.fromFieldPath("[Min]courses<id"));
    }

    @Test
    void fromFieldPathReturnsNullForPlainOrUnknownPaths() {
        assertNull(AggregateType.fromFieldPath(null));
        assertNull(AggregateType.fromFieldPath("user.name"));
        assertNull(AggregateType.fromFieldPath("[Median]age"));
        assertNull(AggregateType.fromFieldPath("[Count"));
    }

    @Test
    void isAggregateOnlyLooksAtThePrefix() {
        assertTrue(AggregateType.isAggregate("[Count]id"));
        assertTrue(AggregateType.isAggregate("[Median]age"));
        assertFalse(AggregateType.isAggregate("user.name"));
        assertFalse(AggregateType.isAggregate(null));
    }

    @Test
    void parseFailsForUnknownAggregates() {
        assertEquals(AggregateType.SUM, AggregateType.parse("[Sum]total"));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> AggregateType.parse("[Median]age"));
        assertTrue(exception.getMessage().contains("[Median]age"));
        assertTrue(exception.getMessage().contains("[CountDistinct]"));
    }

    @Test
    void extractFieldPathRemovesThePrefix() {
        assertEquals("user.address.city", AggregateType.extractFieldPath("[Count]user.address.city"));
        assertEquals("courses<id", AggregateType.extractFieldPath("[Count] courses<id"));
        assertEquals("", AggregateType.extractFieldPath("[Count]"));
        assertEquals("user.name", AggregateType.extractFieldPath("user.name"));
        assertNull(AggregateType.extractFieldPath(null));
    }

    @Test
    void withPathPrefixKeepsTheAggregateInFront() {
        assertEquals("[Count]students.id", AggregateType.withPathPrefix("[Count]id", "students."));
        assertEquals("[Sum]orders.items.price", AggregateType.withPathPrefix("[Sum]price", "orders.items."));
        assertEquals("students.name", AggregateType.withPathPrefix("name", "students."));
        assertEquals("[Count]id", AggregateType.withPathPrefix("[Count]id", ""));
        assertEquals("name", AggregateType.withPathPrefix("name", ""));
    }
}
