package com.beyt.jdq.core.resolver.expression;

import com.beyt.jdq.core.model.Criteria;
import com.beyt.jdq.core.model.CriteriaList;
import com.beyt.jdq.core.model.enums.CriteriaOperator;
import com.beyt.jdq.core.model.enums.Order;
import com.beyt.jdq.core.model.exception.DynamicQueryExpressionException;
import org.junit.jupiter.api.Test;
import org.springframework.data.util.Pair;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QueryExpressionParserTest {

    // ------------------------------------------------------------------------------------------------
    // where: conditions
    // ------------------------------------------------------------------------------------------------

    @Test
    void everyOperatorMapsToItsCriteriaOperator() {
        assertCondition(single("name:eq:Ali"), "name", CriteriaOperator.EQUAL, "Ali");
        assertCondition(single("name:!eq:Ali"), "name", CriteriaOperator.NOT_EQUAL, "Ali");
        assertCondition(single("age:gt:18"), "age", CriteriaOperator.GREATER_THAN, "18");
        assertCondition(single("age:ge:18"), "age", CriteriaOperator.GREATER_THAN_OR_EQUAL, "18");
        assertCondition(single("age:lt:18"), "age", CriteriaOperator.LESS_THAN, "18");
        assertCondition(single("age:le:18"), "age", CriteriaOperator.LESS_THAN_OR_EQUAL, "18");
        assertCondition(single("name:contains:Ali"), "name", CriteriaOperator.CONTAIN, "Ali");
        assertCondition(single("name:!contains:Ali"), "name", CriteriaOperator.DOES_NOT_CONTAIN, "Ali");
        assertCondition(single("name:starts:Ali"), "name", CriteriaOperator.START_WITH, "Ali");
        assertCondition(single("name:ends:Ali"), "name", CriteriaOperator.END_WITH, "Ali");
    }

    @Test
    void nullOperatorsTakeNoValue() {
        // SPECIFIED false = the field is null, SPECIFIED true = the field has a value
        assertCondition(single("deletedAt:null"), "deletedAt", CriteriaOperator.SPECIFIED, "false");
        assertCondition(single("deletedAt:!null"), "deletedAt", CriteriaOperator.SPECIFIED, "true");
    }

    @Test
    void operatorsAndOrAreNotCaseSensitive() {
        CriteriaList list = QueryExpressionParser.parseWhere("name:CONTAINS:Ali;OR;deletedAt:Null");

        assertCondition(list.get(0), "name", CriteriaOperator.CONTAIN, "Ali");
        assertEquals(CriteriaOperator.OR, list.get(1).getOperation());
        assertCondition(list.get(2), "deletedAt", CriteriaOperator.SPECIFIED, "false");
    }

    @Test
    void severalValuesAreSeparatedByComma() {
        assertCondition(single("status:eq:ACTIVE,PENDING,BLOCKED"), "status", CriteriaOperator.EQUAL, "ACTIVE", "PENDING", "BLOCKED");
        assertCondition(single("name:contains:Ali,Veli"), "name", CriteriaOperator.CONTAIN, "Ali", "Veli");
    }

    @Test
    void joinSyntaxOfFieldsIsKept() {
        assertCondition(single("user.address.city:eq:Ankara"), "user.address.city", CriteriaOperator.EQUAL, "Ankara");
        assertCondition(single("department<name:eq:Physics"), "department<name", CriteriaOperator.EQUAL, "Physics");
        assertCondition(single("a>b:eq:1"), "a>b", CriteriaOperator.EQUAL, "1");
    }

    @Test
    void plainValuesAreTakenExactly() {
        assertCondition(single("name:eq:Ali Veli"), "name", CriteriaOperator.EQUAL, "Ali Veli");
        assertCondition(single("name:eq: Ali "), "name", CriteriaOperator.EQUAL, " Ali ");
        assertCondition(single("createdAt:ge:2024-01-01T10:30:00"), "createdAt", CriteriaOperator.GREATER_THAN_OR_EQUAL, "2024-01-01T10:30:00");
        assertCondition(single("url:eq:http://example.org/a?b=c&d=e#f"), "url", CriteriaOperator.EQUAL, "http://example.org/a?b=c&d=e#f");
        assertCondition(single("name:eq:"), "name", CriteriaOperator.EQUAL, "");
        assertCondition(single("name:eq:a,,b"), "name", CriteriaOperator.EQUAL, "a", "", "b");
        assertCondition(single("note:contains:it's 100% \"ok\" ~ a+b"), "note", CriteriaOperator.CONTAIN, "it's 100% \"ok\" ~ a+b");
    }

    @Test
    void spacesAroundFieldsAndOperatorsAreIgnored() {
        CriteriaList list = QueryExpressionParser.parseWhere(" name : eq :Ali; age : null ; ( id:gt:1 ) ");

        assertCondition(list.get(0), "name", CriteriaOperator.EQUAL, "Ali");
        assertCondition(list.get(1), "age", CriteriaOperator.SPECIFIED, "false");
        assertEquals(CriteriaOperator.PARENTHES, list.get(2).getOperation());
    }

    // ------------------------------------------------------------------------------------------------
    // where: and / or / parentheses - the same structure the Java API builds
    // ------------------------------------------------------------------------------------------------

    @Test
    void semicolonSeparatedConditionsAreAList() {
        CriteriaList list = QueryExpressionParser.parseWhere("name:contains:Ali;age:ge:18;status:eq:ACTIVE,PENDING");

        assertEquals(3, list.size());
        assertCondition(list.get(0), "name", CriteriaOperator.CONTAIN, "Ali");
        assertCondition(list.get(1), "age", CriteriaOperator.GREATER_THAN_OR_EQUAL, "18");
        assertCondition(list.get(2), "status", CriteriaOperator.EQUAL, "ACTIVE", "PENDING");
    }

    @Test
    void orIsAnItemOfTheListLikeCriteriaOr() {
        CriteriaList list = QueryExpressionParser.parseWhere("a:eq:1;b:eq:2;or;c:eq:3");

        assertEquals(4, list.size());
        assertEquals(CriteriaOperator.OR, list.get(2).getOperation());
        assertEquals(Criteria.OR().getKey(), list.get(2).getKey());
        assertEquals(Criteria.OR().getValues(), list.get(2).getValues());
    }

    @Test
    void parenthesesBecomeAParenthesesCriteria() {
        CriteriaList list = QueryExpressionParser.parseWhere("status:eq:ACTIVE;(name:contains:Ali;or;surname:contains:Ali);age:ge:18");

        assertEquals(3, list.size());
        assertEquals(CriteriaOperator.PARENTHES, list.get(1).getOperation());
        assertEquals(1, list.get(1).getValues().size());

        CriteriaList group = group(list.get(1));
        assertEquals(3, group.size());
        assertCondition(group.get(0), "name", CriteriaOperator.CONTAIN, "Ali");
        assertEquals(CriteriaOperator.OR, group.get(1).getOperation());
        assertCondition(group.get(2), "surname", CriteriaOperator.CONTAIN, "Ali");
        assertCondition(list.get(2), "age", CriteriaOperator.GREATER_THAN_OR_EQUAL, "18");
    }

    @Test
    void parenthesesCanBeNested() {
        CriteriaList list = QueryExpressionParser.parseWhere("(a:eq:1;or;(b:eq:2;(c:eq:3;or;d:null)))");

        CriteriaList first = group(list.get(0));
        assertCondition(first.get(0), "a", CriteriaOperator.EQUAL, "1");
        CriteriaList second = group(first.get(2));
        assertCondition(second.get(0), "b", CriteriaOperator.EQUAL, "2");
        CriteriaList third = group(second.get(1));
        assertCondition(third.get(0), "c", CriteriaOperator.EQUAL, "3");
        assertCondition(third.get(2), "d", CriteriaOperator.SPECIFIED, "false");
    }

    @Test
    void deepNestingDoesNotExhaustTheStack() {
        int depth = 20_000;
        CriteriaList list = QueryExpressionParser.parseWhere("(".repeat(depth) + "a:eq:1" + ")".repeat(depth));

        Criteria current = list.get(0);
        for (int i = 1; i < depth; i++) {
            current = group(current).get(0);
        }
        assertCondition(group(current).get(0), "a", CriteriaOperator.EQUAL, "1");
    }

    @Test
    void emptyExpressionIsAnEmptyList() {
        assertTrue(QueryExpressionParser.parseWhere(null).isEmpty());
        assertTrue(QueryExpressionParser.parseWhere("").isEmpty());
        assertTrue(QueryExpressionParser.parseWhere("   ").isEmpty());
    }

    // ------------------------------------------------------------------------------------------------
    // where: Base64 values
    // ------------------------------------------------------------------------------------------------

    @Test
    void doubleColonMeansBase64() {
        assertCondition(single("name:contains::QWxp"), "name", CriteriaOperator.CONTAIN, "Ali");
        assertCondition(single("city:eq::QW5rYXJh,SXptaXI"), "city", CriteriaOperator.EQUAL, "Ankara", "Izmir");
        assertCondition(single("name:eq::"), "name", CriteriaOperator.EQUAL, "");
    }

    @Test
    void base64ValueCanContainEveryStructuralCharacter() {
        String text = "Istanbul, Turkey; (TR) : 'x' or (a;b)";
        CriteriaList list = QueryExpressionParser.parseWhere("city:eq::" + urlSafe(text) + ";age:ge:18");

        assertEquals(2, list.size());
        assertCondition(list.get(0), "city", CriteriaOperator.EQUAL, text);
        assertCondition(list.get(1), "age", CriteriaOperator.GREATER_THAN_OR_EQUAL, "18");
    }

    @Test
    void standardAndUrlSafeBase64WithOrWithoutPaddingAreAccepted() {
        // the bytes of this text produce '+' and '/' in standard Base64 and need padding
        String text = "a>b?c~~";
        String standard = Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
        assertTrue(standard.contains("+") && standard.endsWith("="), standard);

        assertCondition(single("f:eq::" + standard), "f", CriteriaOperator.EQUAL, text);
        assertCondition(single("f:eq::" + standard.replace("=", "")), "f", CriteriaOperator.EQUAL, text);
        assertCondition(single("f:eq::" + Base64.getUrlEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8))), "f", CriteriaOperator.EQUAL, text);
        assertCondition(single("f:eq::" + urlSafe(text)), "f", CriteriaOperator.EQUAL, text);
    }

    @Test
    void plusOfStandardBase64ThatArrivedAsSpaceIsAccepted() {
        String text = "a>b?c~~";
        String standard = Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));

        // a '+' in a query string reaches the server as a space
        assertCondition(single("f:eq::" + standard.replace('+', ' ')), "f", CriteriaOperator.EQUAL, text);
    }

    /**
     * Whatever the text is, Base64 brings it back unchanged.
     */
    @Test
    void everyCharacterSurvivesTheRoundTrip() {
        List<String> texts = new ArrayList<>();
        for (int codePoint = 0; codePoint < 0x3000; codePoint++) {
            if (Character.isSurrogate((char) codePoint)) {
                continue;
            }
            texts.add(new String(Character.toChars(codePoint)));
            texts.add("a" + new String(Character.toChars(codePoint)) + "b");
        }
        texts.add("😀 emoji 👩‍👩‍👧‍👦 and 𝔘𝔫𝔦𝔠𝔬𝔡𝔢");
        texts.add("Çağrı Öztürk şişli ĞÜŞİÖÇ ığüşöç");
        texts.add("日本語 한국어 العربية עברית");
        texts.add(";or;(a:eq:1),b:null;;((");
        texts.add("  leading and trailing  ");
        texts.add("line\nbreak\ttab\r\n");
        texts.add("x".repeat(5000));

        for (String text : texts) {
            byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
            for (String encoded : List.of(
                    Base64.getUrlEncoder().withoutPadding().encodeToString(bytes),
                    Base64.getUrlEncoder().encodeToString(bytes),
                    Base64.getEncoder().withoutPadding().encodeToString(bytes),
                    Base64.getEncoder().encodeToString(bytes),
                    Base64.getEncoder().encodeToString(bytes).replace('+', ' '))) {
                CriteriaList list = QueryExpressionParser.parseWhere("(note:contains::" + encoded + "," + encoded + ");id:gt:1");

                Criteria condition = group(list.get(0)).get(0);
                assertEquals(List.of(text, text), condition.getValues(), () -> "text: " + text + " encoded: " + encoded);
                assertCondition(list.get(1), "id", CriteriaOperator.GREATER_THAN, "1");
            }
        }
    }

    // ------------------------------------------------------------------------------------------------
    // where: nothing is guessed
    // ------------------------------------------------------------------------------------------------

    @Test
    void invalidExpressionsAreRejectedWithThePosition() {
        assertWhereError("name", 0, "not a condition");
        assertWhereError("name:eq:Ali;surname", 12, "not a condition");
        assertWhereError("name:like:Ali", 5, "unknown operator 'like'");
        assertWhereError("name:!starts:Ali", 5, "unknown operator '!starts'");
        assertWhereError("name:", 5, "unknown operator ''");
        assertWhereError("name:eq", 7, "needs a value");
        assertWhereError("name:eq;age:gt:1", 7, "needs a value");
        assertWhereError("deletedAt:null:x", 14, "takes no value");
        assertWhereError("age:gt:1,2", 4, "takes a single value");
        assertWhereError(":eq:1", 0, "a condition is expected");
        assertWhereError("a:eq:1;", 7, "a condition is expected");
        assertWhereError("a:eq:1;;b:eq:2", 7, "a condition is expected");
        assertWhereError(";a:eq:1", 0, "a condition is expected");
        assertWhereError("()", 1, "a condition is expected");
        assertWhereError("a:eq:1)", 6, "no matching '('");
        assertWhereError("(a:eq:1", 0, "never closed");
        assertWhereError("a:eq:1;((b:eq:2)", 7, "never closed");
        assertWhereError("(a:eq:1)(b:eq:2)", 8, "';' or ')' is expected");
        assertWhereError("a:null,b", 6, "';' or ')' is expected");
        assertWhereError("name:eq:f(x)", 9, "can not contain '('");
    }

    @Test
    void orNeedsAConditionOnBothSides() {
        assertWhereError("or;a:eq:1", 0, "needs a condition before");
        assertWhereError("a:eq:1;or", 9, "needs a condition after");
        assertWhereError("a:eq:1;or;or;b:eq:2", 10, "can not follow another 'or'");
        assertWhereError("(a:eq:1;or);b:eq:2", 10, "needs a condition after");
        assertWhereError("a:eq:1;(or;b:eq:2)", 8, "needs a condition before");
    }

    @Test
    void invalidBase64IsRejected() {
        assertWhereError("name:eq::Ali Veli!", 17, "can not be part of a Base64 value");
        assertWhereError("name:eq::Çağrı", 9, "can not be part of a Base64 value");
        assertWhereError("name:eq::Q", 9, "not valid Base64");
        assertWhereError("name:eq::QWxp(", 13, "can not be part of a Base64 value");
        // a forgotten encoding that happens to look like Base64 does not decode to text
        assertWhereError("name:eq::Ankara", 9, "not UTF-8 text");
        assertWhereError("name:eq::QWxp,Ankara", 14, "not UTF-8 text");
    }

    // ------------------------------------------------------------------------------------------------
    // select / sort
    // ------------------------------------------------------------------------------------------------

    @Test
    void selectTakesFieldsWithOptionalAliases() {
        assertEquals(List.of(Pair.of("id", "id"), Pair.of("name", "name"), Pair.of("user.address.city", "town"), Pair.of("roles<name", "role")),
                QueryExpressionParser.parseSelect("id, name ,user.address.city:town,roles<name : role"));
    }

    @Test
    void selectWithoutAliasUsesTheLastPartOfThePath() {
        assertEquals(List.of(Pair.of("user.address.city", "city"), Pair.of("department<name", "name")),
                QueryExpressionParser.parseSelect("user.address.city,department<name"));
    }

    @Test
    void sortTakesFieldsWithOptionalDirection() {
        assertEquals(List.of(Pair.of("age", Order.DESC), Pair.of("name", Order.ASC), Pair.of("user.id", Order.ASC), Pair.of("roles.id", Order.DESC)),
                QueryExpressionParser.parseSort("-age,name, +user.id , - roles.id"));
    }

    @Test
    void emptySelectAndSortAreEmptyLists() {
        assertTrue(QueryExpressionParser.parseSelect(null).isEmpty());
        assertTrue(QueryExpressionParser.parseSelect(" ").isEmpty());
        assertTrue(QueryExpressionParser.parseSort(null).isEmpty());
        assertTrue(QueryExpressionParser.parseSort("").isEmpty());
    }

    @Test
    void invalidSelectAndSortAreRejected() {
        assertError("select", 3, "a field is expected", () -> QueryExpressionParser.parseSelect("id,,name"));
        assertError("select", 3, "a field is expected", () -> QueryExpressionParser.parseSelect("id,"));
        assertError("select", 0, "a field is expected before ':'", () -> QueryExpressionParser.parseSelect(":alias"));
        assertError("select", 3, "an alias is expected", () -> QueryExpressionParser.parseSelect("id,name:"));
        assertError("select", 0, "an alias is expected", () -> QueryExpressionParser.parseSelect("a:b:c"));
        assertError("sort", 4, "a field is expected", () -> QueryExpressionParser.parseSort("age,,name"));
        assertError("sort", 4, "a field is expected", () -> QueryExpressionParser.parseSort("age,-"));
    }

    // ------------------------------------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------------------------------------

    private static Criteria single(String expression) {
        CriteriaList list = QueryExpressionParser.parseWhere(expression);
        assertEquals(1, list.size(), expression);
        return list.get(0);
    }

    private static CriteriaList group(Criteria criteria) {
        assertEquals(CriteriaOperator.PARENTHES, criteria.getOperation());
        return (CriteriaList) criteria.getValues().get(0);
    }

    private static void assertCondition(Criteria criteria, String key, CriteriaOperator operator, Object... values) {
        assertEquals(key, criteria.getKey());
        assertEquals(operator, criteria.getOperation());
        assertEquals(List.of(values), criteria.getValues());
    }

    private static String urlSafe(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static void assertWhereError(String expression, int position, String messagePart) {
        assertError("where", position, messagePart, () -> QueryExpressionParser.parseWhere(expression));
    }

    private static void assertError(String parameter, int position, String messagePart, Runnable call) {
        DynamicQueryExpressionException exception = assertThrows(DynamicQueryExpressionException.class, call::run);
        assertEquals(parameter, exception.getParameter(), exception.getMessage());
        assertTrue(exception.getMessage().contains(messagePart), exception.getMessage());
        assertEquals(position, exception.getPosition(), exception.getMessage());
    }
}
