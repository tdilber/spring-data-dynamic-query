package com.beyt.jdq.core.resolver.expression;

import com.beyt.jdq.core.helper.QueryHelper;
import com.beyt.jdq.core.model.Criteria;
import com.beyt.jdq.core.model.CriteriaList;
import com.beyt.jdq.core.model.enums.CriteriaOperator;
import com.beyt.jdq.core.model.enums.Order;
import com.beyt.jdq.core.model.exception.DynamicQueryExpressionException;
import org.springframework.data.util.Pair;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Parser of the expression style request parameters.
 *
 * <h2>where</h2>
 * <pre>
 * name:contains:Ali;age:ge:18                      name contains Ali AND age &gt;= 18
 * name:contains:Ali;or;surname:contains:Ali        ... OR ...
 * status:eq:ACTIVE;(age:lt:18;or;age:gt:65)        parentheses, can be nested
 * status:eq:ACTIVE,PENDING                         several values
 * deletedAt:null    deletedAt:!null                operators without a value
 * name:contains::QWxpIFZlbGk                       "::" = the value is Base64 (UTF-8), any text can be sent this way
 * </pre>
 * The result is the same {@link CriteriaList} the Java API builds: a list is AND, an {@code or} item splits the list
 * in two exactly like {@link Criteria#OR()}, a group is a {@link CriteriaOperator#PARENTHES} criteria.
 * <p>
 * Operators: {@code eq}, {@code !eq}, {@code gt}, {@code ge}, {@code lt}, {@code le}, {@code contains},
 * {@code !contains}, {@code starts}, {@code ends}, {@code null}, {@code !null}.
 * <p>
 * A plain value is taken as it is, up to the next {@code ;}, {@code ,} or {@code )}. It can not contain
 * {@code ; , ( )}; such values are sent Base64 encoded with {@code ::}. Standard and URL safe Base64 are both
 * accepted, with or without padding.
 *
 * <h2>select</h2>
 * {@code id,name,user.address.city:city} - a field, optionally followed by {@code :alias}. Without an alias the
 * last part of the field path is used.
 *
 * <h2>sort</h2>
 * {@code -age,name} - a leading {@code -} sorts descending.
 * <p>
 * Nothing is guessed: whatever does not match fails with a {@link DynamicQueryExpressionException}.
 */
public final class QueryExpressionParser {

    private static final String WHERE = "where";
    private static final String SELECT = "select";
    private static final String SORT = "sort";

    private static final Map<String, CriteriaOperator> VALUE_OPERATORS = Map.of(
            "eq", CriteriaOperator.EQUAL,
            "!eq", CriteriaOperator.NOT_EQUAL,
            "gt", CriteriaOperator.GREATER_THAN,
            "ge", CriteriaOperator.GREATER_THAN_OR_EQUAL,
            "lt", CriteriaOperator.LESS_THAN,
            "le", CriteriaOperator.LESS_THAN_OR_EQUAL,
            "contains", CriteriaOperator.CONTAIN,
            "!contains", CriteriaOperator.DOES_NOT_CONTAIN,
            "starts", CriteriaOperator.START_WITH,
            "ends", CriteriaOperator.END_WITH);

    private static final String IS_NULL = "null";
    private static final String IS_NOT_NULL = "!null";

    private static final Set<CriteriaOperator> SINGLE_VALUE_OPERATORS = EnumSet.of(
            CriteriaOperator.GREATER_THAN, CriteriaOperator.GREATER_THAN_OR_EQUAL,
            CriteriaOperator.LESS_THAN, CriteriaOperator.LESS_THAN_OR_EQUAL);

    private QueryExpressionParser() {
    }

    /**
     * @param expression value of the {@code where} parameter, may be null or blank
     * @return the criteria list, empty when there is no expression
     * @throws DynamicQueryExpressionException when the expression can not be understood
     */
    public static CriteriaList parseWhere(String expression) {
        if (expression == null || expression.isBlank()) {
            return new CriteriaList();
        }
        return new WhereParser(expression).parse();
    }

    /**
     * @param expression value of the {@code select} parameter, may be null or blank
     * @return pairs of field and alias
     * @throws DynamicQueryExpressionException when the expression can not be understood
     */
    public static List<Pair<String, String>> parseSelect(String expression) {
        List<Pair<String, String>> result = new ArrayList<>();
        for (Item item : split(SELECT, expression)) {
            int colon = item.text.indexOf(':');
            if (colon < 0) {
                result.add(Pair.of(item.text, QueryHelper.getFieldName(item.text)));
                continue;
            }
            String field = item.text.substring(0, colon).trim();
            String alias = item.text.substring(colon + 1).trim();
            if (field.isEmpty()) {
                throw new DynamicQueryExpressionException(SELECT, item.position, "a field is expected before ':'");
            }
            if (alias.isEmpty() || alias.indexOf(':') >= 0) {
                throw new DynamicQueryExpressionException(SELECT, item.position, "an alias is expected after ':' in '" + item.text + "'");
            }
            result.add(Pair.of(field, alias));
        }
        return result;
    }

    /**
     * @param expression value of the {@code sort} parameter, may be null or blank
     * @return pairs of field and direction
     * @throws DynamicQueryExpressionException when the expression can not be understood
     */
    public static List<Pair<String, Order>> parseSort(String expression) {
        List<Pair<String, Order>> result = new ArrayList<>();
        for (Item item : split(SORT, expression)) {
            Order order = Order.ASC;
            String field = item.text;
            if (field.startsWith("-") || field.startsWith("+")) {
                order = field.startsWith("-") ? Order.DESC : Order.ASC;
                field = field.substring(1).trim();
            }
            if (field.isEmpty()) {
                throw new DynamicQueryExpressionException(SORT, item.position, "a field is expected after '" + item.text + "'");
            }
            result.add(Pair.of(field, order));
        }
        return result;
    }

    /**
     * Decodes a Base64 value into text. Standard and URL safe Base64 are accepted, with or without padding. A space
     * is read as '+', because that is what a '+' in a query string turns into.
     */
    static String decodeBase64(String parameter, String encoded, int position) {
        int end = encoded.length();
        while (end > 0 && encoded.charAt(end - 1) == '=') {
            end--;
        }

        StringBuilder standard = new StringBuilder(end);
        for (int i = 0; i < end; i++) {
            char c = encoded.charAt(i);
            if (c == '-' || c == ' ') {
                standard.append('+');
            } else if (c == '_') {
                standard.append('/');
            } else if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '+' || c == '/') {
                standard.append(c);
            } else {
                throw new DynamicQueryExpressionException(parameter, position + i, "'" + c + "' can not be part of a Base64 value (a value after '::' must be Base64)");
            }
        }

        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(standard.toString());
        } catch (IllegalArgumentException e) {
            throw new DynamicQueryExpressionException(parameter, position, "the value after '::' is not valid Base64");
        }

        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            throw new DynamicQueryExpressionException(parameter, position, "the Base64 value after '::' is not UTF-8 text");
        }
    }

    private static List<Item> split(String parameter, String expression) {
        List<Item> items = new ArrayList<>();
        if (expression == null || expression.isBlank()) {
            return items;
        }

        int start = 0;
        while (true) {
            int comma = expression.indexOf(',', start);
            int end = comma < 0 ? expression.length() : comma;
            String text = expression.substring(start, end).trim();
            if (text.isEmpty()) {
                throw new DynamicQueryExpressionException(parameter, start, "a field is expected");
            }
            items.add(new Item(text, start));
            if (comma < 0) {
                return items;
            }
            start = comma + 1;
        }
    }

    private static final class Item {
        private final String text;
        private final int position;

        private Item(String text, int position) {
            this.text = text;
            this.position = position;
        }
    }

    /**
     * Reads the where expression from left to right. Groups are kept on a stack instead of using recursion, so the
     * nesting depth of a request can not exhaust the call stack.
     */
    private static final class WhereParser {
        private final String text;
        private int pos = 0;

        private WhereParser(String text) {
            this.text = text;
        }

        private CriteriaList parse() {
            Deque<CriteriaList> outerLists = new ArrayDeque<>();
            Deque<Integer> groupStarts = new ArrayDeque<>();
            CriteriaList current = new CriteriaList();
            boolean itemExpected = true;

            while (true) {
                skipSpaces();

                if (itemExpected) {
                    if (atEnd()) {
                        throw error(pos, "a condition is expected");
                    }
                    char c = text.charAt(pos);
                    if (c == '(') {
                        outerLists.push(current);
                        groupStarts.push(pos);
                        current = new CriteriaList();
                        pos++;
                        continue;
                    }
                    if (c == ')' || c == ';' || c == ',' || c == ':') {
                        throw error(pos, "a condition is expected");
                    }

                    int itemStart = pos;
                    Criteria item = readItem();
                    if (item.getOperation() == CriteriaOperator.OR) {
                        if (current.isEmpty()) {
                            throw error(itemStart, "'or' needs a condition before it");
                        }
                        if (current.get(current.size() - 1).getOperation() == CriteriaOperator.OR) {
                            throw error(itemStart, "'or' can not follow another 'or'");
                        }
                    }
                    current.add(item);
                    itemExpected = false;
                    continue;
                }

                if (atEnd()) {
                    break;
                }
                char c = text.charAt(pos);
                if (c == ';') {
                    pos++;
                    itemExpected = true;
                } else if (c == ')') {
                    if (outerLists.isEmpty()) {
                        throw error(pos, "')' has no matching '('");
                    }
                    checkDoesNotEndWithOr(current);
                    CriteriaList group = current;
                    current = outerLists.pop();
                    groupStarts.pop();
                    current.add(new Criteria("", CriteriaOperator.PARENTHES, (Object) group));
                    pos++;
                } else {
                    throw error(pos, "';' or ')' is expected");
                }
            }

            if (!outerLists.isEmpty()) {
                throw error(groupStarts.peek(), "'(' is never closed");
            }
            checkDoesNotEndWithOr(current);
            return current;
        }

        private void checkDoesNotEndWithOr(CriteriaList list) {
            if (!list.isEmpty() && list.get(list.size() - 1).getOperation() == CriteriaOperator.OR) {
                throw error(pos, "'or' needs a condition after it");
            }
        }

        private Criteria readItem() {
            int itemStart = pos;
            String field = readUntil(":;(),").trim();

            if (atEnd() || text.charAt(pos) != ':') {
                if (field.equalsIgnoreCase("or")) {
                    return Criteria.OR();
                }
                throw error(itemStart, "'" + field + "' is not a condition, expected field:operator:value");
            }
            pos++;

            int operatorStart = pos;
            String operator = readUntil(":;(),").trim().toLowerCase(Locale.ROOT);

            if (operator.equals(IS_NULL) || operator.equals(IS_NOT_NULL)) {
                if (!atEnd() && text.charAt(pos) == ':') {
                    throw error(pos, "operator '" + operator + "' takes no value");
                }
                // SPECIFIED true = the field has a value, SPECIFIED false = the field is null
                return new Criteria(field, CriteriaOperator.SPECIFIED, operator.equals(IS_NOT_NULL) ? "true" : "false");
            }

            CriteriaOperator criteriaOperator = VALUE_OPERATORS.get(operator);
            if (criteriaOperator == null) {
                throw error(operatorStart, "unknown operator '" + operator + "'");
            }
            if (atEnd() || text.charAt(pos) != ':') {
                throw error(pos, "operator '" + operator + "' needs a value");
            }
            pos++;

            boolean base64 = !atEnd() && text.charAt(pos) == ':';
            if (base64) {
                pos++;
            }

            List<Object> values = new ArrayList<>();
            while (true) {
                int valueStart = pos;
                String value = readUntil(";,()");
                if (!atEnd() && text.charAt(pos) == '(') {
                    throw error(pos, base64
                            ? "'(' can not be part of a Base64 value (a value after '::' must be Base64)"
                            : "a plain value can not contain '(', send the value Base64 encoded with '::'");
                }
                values.add(base64 ? decodeBase64(WHERE, value, valueStart) : value);
                if (!atEnd() && text.charAt(pos) == ',') {
                    pos++;
                    continue;
                }
                break;
            }

            if (values.size() > 1 && SINGLE_VALUE_OPERATORS.contains(criteriaOperator)) {
                throw error(operatorStart, "operator '" + operator + "' takes a single value");
            }
            return new Criteria(field, criteriaOperator, values.toArray());
        }

        private String readUntil(String stopCharacters) {
            int start = pos;
            while (pos < text.length() && stopCharacters.indexOf(text.charAt(pos)) < 0) {
                pos++;
            }
            return text.substring(start, pos);
        }

        private void skipSpaces() {
            while (pos < text.length() && text.charAt(pos) == ' ') {
                pos++;
            }
        }

        private boolean atEnd() {
            return pos >= text.length();
        }

        private DynamicQueryExpressionException error(int position, String problem) {
            return new DynamicQueryExpressionException(WHERE, position, problem);
        }
    }
}
