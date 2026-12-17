package com.beyt.jdq.jpa.presetation;

import com.beyt.jdq.core.model.Criteria;
import com.beyt.jdq.core.model.CriteriaList;
import com.beyt.jdq.core.model.DynamicQuery;
import com.beyt.jdq.core.model.annotation.JdqField;
import com.beyt.jdq.core.model.annotation.JdqModel;
import com.beyt.jdq.core.model.annotation.JdqSubModel;
import com.beyt.jdq.core.model.enums.CriteriaOperator;
import com.beyt.jdq.core.model.enums.Order;
import com.beyt.jdq.core.model.exception.DynamicQueryIllegalArgumentException;
import com.beyt.jdq.core.model.exception.DynamicQueryNoAvailableOperationException;
import com.beyt.jdq.core.model.exception.DynamicQueryValueSerializeException;
import com.beyt.jdq.jpa.BaseTestInstance;
import com.beyt.jdq.jpa.TestApplication;
import com.beyt.jdq.jpa.util.PresentationUtil;
import jakarta.persistence.Tuple;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.function.Executable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.util.Pair;
import org.springframework.test.annotation.DirtiesContext;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.beyt.jdq.core.model.builder.QuerySimplifier.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for aggregate expressions with GROUP BY and HAVING.
 * <p>
 * Aggregates are written as a prefix on the field path: {@code [Count]}, {@code [CountDistinct]}, {@code [Sum]},
 * {@code [Avg]}, {@code [Max]}, {@code [Min]}. They can be used in SELECT, HAVING and ORDER BY.
 * <p>
 * Test data (see {@link BaseTestInstance}):
 * <ul>
 *     <li>11 students, 10 of them have an address. States: AZ, CA(2), FL, GA, IL, NY, PA, TX(2)</li>
 *     <li>10 courses. active=true: capacities 50, 60, 20, 54 / active=false: 10 / active=null: 250, 250, 250, 40, 30</li>
 *     <li>"Calculus I" and "Physics I" have 2 students, every other course has 1. "Talha Dilber" has no course.</li>
 * </ul>
 */
@SpringBootTest(classes = TestApplication.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
public class S13_GroupBy_Having_Aggregate extends BaseTestInstance {

    // ------------------------------------------------------------------------------------------------
    // SELECT aggregates
    // ------------------------------------------------------------------------------------------------

    /**
     * select address.state, count(id) from student join address group by address.state order by address.state
     */
    @Test
    public void countGroupedByJoinedField() {
        DynamicQuery dynamicQuery = studentCountPerState();

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = studentRepository.findAllAsTuple(dynamicQuery);

        assertGroups(orderedMap("AZ", 1L, "CA", 2L, "FL", 1L, "GA", 1L, "IL", 1L, "NY", 1L, "PA", 1L, "TX", 2L),
                toOrderedMap(results, "state", "studentCount"));
    }

    @Test
    public void countDistinctWithoutGroupBy() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("[CountDistinct]address.state", "distinctStates"));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = studentRepository.findAllAsTuple(dynamicQuery);

        assertEquals(1, results.size());
        assertEquals(8L, results.get(0).get("distinctStates"));
    }

    /**
     * [Count] without a field (or [Count]*) counts rows.
     */
    @Test
    public void countRows() {
        for (String countAll : List.of("[Count]", "[Count]*")) {
            DynamicQuery dynamicQuery = new DynamicQuery();
            dynamicQuery.getSelect().add(Pair.of(countAll, "total"));

            List<Tuple> results = studentRepository.findAllAsTuple(dynamicQuery);

            assertEquals(1, results.size());
            assertEquals(11L, results.get(0).get("total"));
        }
    }

    /**
     * SUM of an Integer field is returned as Long (SQL semantics), so it can not overflow the field type.
     */
    @Test
    public void sumOfIntegerFieldIsLong() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("active", "isActive"));
        dynamicQuery.getSelect().add(Pair.of("[Sum]maxStudentCount", "totalCapacity"));
        dynamicQuery.setGroupBy(List.of("active"));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = courseRepository.findAllAsTuple(dynamicQuery);

        Map<Object, Object> expected = new HashMap<>();
        expected.put(true, 184L);
        expected.put(false, 10L);
        expected.put(null, 820L);
        assertEquals(expected, toMap(results, "isActive", "totalCapacity"));
        results.forEach(tuple -> assertInstanceOf(Long.class, tuple.get("totalCapacity")));
    }

    @Test
    public void avgIsDouble() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("active", "isActive"));
        dynamicQuery.getSelect().add(Pair.of("[Avg]maxStudentCount", "avgCapacity"));
        dynamicQuery.setGroupBy(List.of("active"));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = courseRepository.findAllAsTuple(dynamicQuery);

        Map<Object, Object> expected = new HashMap<>();
        expected.put(true, 46.0);
        expected.put(false, 10.0);
        expected.put(null, 164.0);
        assertEquals(expected, toMap(results, "isActive", "avgCapacity"));
    }

    @Test
    public void minAndMaxKeepTheFieldType() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("active", "isActive"));
        dynamicQuery.getSelect().add(Pair.of("[Min]maxStudentCount", "minCapacity"));
        dynamicQuery.getSelect().add(Pair.of("[Max]maxStudentCount", "maxCapacity"));
        dynamicQuery.setGroupBy(List.of("active"));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = courseRepository.findAllAsTuple(dynamicQuery);

        Map<Object, Object> expectedMin = new HashMap<>();
        expectedMin.put(true, 20);
        expectedMin.put(false, 10);
        expectedMin.put(null, 30);
        Map<Object, Object> expectedMax = new HashMap<>();
        expectedMax.put(true, 60);
        expectedMax.put(false, 10);
        expectedMax.put(null, 250);
        assertEquals(expectedMin, toMap(results, "isActive", "minCapacity"));
        assertEquals(expectedMax, toMap(results, "isActive", "maxCapacity"));
    }

    /**
     * MIN / MAX are not limited to numbers, they work for every comparable field.
     */
    @Test
    public void minAndMaxOnStringAndDate() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("[Min]name", "firstName"));
        dynamicQuery.getSelect().add(Pair.of("[Max]name", "lastName"));
        dynamicQuery.getSelect().add(Pair.of("[Min]startDate", "firstStart"));
        dynamicQuery.getSelect().add(Pair.of("[Max]startDate", "lastStart"));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = courseRepository.findAllAsTuple(dynamicQuery);

        assertEquals(1, results.size());
        Tuple tuple = results.get(0);
        assertEquals("Biology I", tuple.get("firstName"));
        assertEquals("Physics II", tuple.get("lastName"));
        assertEquals(Timestamp.valueOf("2013-06-18 00:00:00").getTime(), ((Date) tuple.get("firstStart")).getTime());
        assertEquals(Timestamp.valueOf("2025-06-18 00:00:00").getTime(), ((Date) tuple.get("lastStart")).getTime());
    }

    @Test
    public void multipleAggregatesInOneQuery() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("active", "isActive"));
        dynamicQuery.getSelect().add(Pair.of("[Count]id", "courseCount"));
        dynamicQuery.getSelect().add(Pair.of("[Sum]maxStudentCount", "totalCapacity"));
        dynamicQuery.getSelect().add(Pair.of("[Avg]maxStudentCount", "avgCapacity"));
        dynamicQuery.getSelect().add(Pair.of("[Min]maxStudentCount", "minCapacity"));
        dynamicQuery.getSelect().add(Pair.of("[Max]maxStudentCount", "maxCapacity"));
        dynamicQuery.setGroupBy(List.of("active"));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<CourseStats> results = courseRepository.findAll(dynamicQuery, CourseStats.class);
        PresentationUtil.prettyPrint(results);

        assertEquals(3, results.size());
        Map<Boolean, CourseStats> byActive = new HashMap<>();
        results.forEach(stats -> byActive.put(stats.getIsActive(), stats));
        assertCourseStats(byActive.get(true), 4L, 184L, 46.0, 20, 60);
        assertCourseStats(byActive.get(false), 1L, 10L, 10.0, 10, 10);
        assertCourseStats(byActive.get(null), 5L, 820L, 164.0, 30, 250);
    }

    /**
     * "courses.id" joins the collection with an INNER join: students without a course are not in the result.
     */
    @Test
    public void countOnInnerJoinedCollection() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("name", "studentName"));
        dynamicQuery.getSelect().add(Pair.of("[Count]courses.id", "courseCount"));
        dynamicQuery.setGroupBy(List.of("name"));
        dynamicQuery.setOrderBy(List.of(Pair.of("name", Order.ASC)));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = studentRepository.findAllAsTuple(dynamicQuery);

        assertGroups(orderedMap("Daniel Anderson", 1L, "David Moore", 1L, "Emily Davis", 1L, "Jane Smith", 2L,
                        "Jennifer Thomas", 1L, "Jessica Taylor", 1L, "John Doe", 2L, "Michael Miller", 1L,
                        "Robert Johnson", 1L, "Sarah Wilson", 1L),
                toOrderedMap(results, "studentName", "courseCount"));
    }

    /**
     * "courses&lt;id" joins the collection with a LEFT join: students without a course are counted as 0.
     */
    @Test
    public void countOnLeftJoinedCollection() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("name", "studentName"));
        dynamicQuery.getSelect().add(Pair.of("[Count]courses<id", "courseCount"));
        dynamicQuery.setGroupBy(List.of("name"));
        dynamicQuery.setOrderBy(List.of(Pair.of("name", Order.ASC)));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = studentRepository.findAllAsTuple(dynamicQuery);

        Map<Object, Object> counts = toOrderedMap(results, "studentName", "courseCount");
        assertEquals(11, counts.size());
        assertEquals(0L, counts.get("Talha Dilber"));
        assertEquals(2L, counts.get("John Doe"));
        assertEquals(1L, counts.get("Sarah Wilson"));
    }

    // ------------------------------------------------------------------------------------------------
    // Projections: class with setters, record, @JdqModel
    // ------------------------------------------------------------------------------------------------

    @Test
    public void projectionToClassWithSetters() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("address.city", "city"));
        dynamicQuery.getSelect().add(Pair.of("[Count]id", "studentCount"));
        dynamicQuery.setGroupBy(List.of("address.city"));
        dynamicQuery.setOrderBy(List.of(Pair.of("address.city", Order.ASC)));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<CityCount> results = studentRepository.findAll(dynamicQuery, CityCount.class);
        PresentationUtil.prettyPrint(results);

        assertEquals(List.of("Atlanta", "Chicago", "Dallas", "Houston", "Los Angeles", "Miami", "New York",
                "Philadelphia", "Phoenix", "San Francisco"), results.stream().map(CityCount::getCity).toList());
        results.forEach(cityCount -> assertEquals(1L, cityCount.getStudentCount()));
    }

    @Test
    public void projectionToRecord() {
        DynamicQuery dynamicQuery = studentCountPerState();

        PresentationUtil.prettyPrint(dynamicQuery);
        List<StateCountRecord> results = studentRepository.findAll(dynamicQuery, StateCountRecord.class);
        PresentationUtil.prettyPrint(results);

        assertEquals(List.of(new StateCountRecord("AZ", 1L), new StateCountRecord("CA", 2L), new StateCountRecord("FL", 1L),
                new StateCountRecord("GA", 1L), new StateCountRecord("IL", 1L), new StateCountRecord("NY", 1L),
                new StateCountRecord("PA", 1L), new StateCountRecord("TX", 2L)), results);
    }

    /**
     * Tuple, class and record projections of the same query return the same values.
     */
    @Test
    public void sameQueryWithDifferentProjections() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("name", "category"));
        dynamicQuery.getSelect().add(Pair.of("[Sum]maxStudentCount", "count"));
        dynamicQuery.setGroupBy(List.of("name"));
        dynamicQuery.setOrderBy(List.of(Pair.of("name", Order.ASC)));
        dynamicQuery.setWhere(CriteriaList.of(Criteria.of("name", CriteriaOperator.START_WITH, "Calculus")));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> tupleResults = courseRepository.findAllAsTuple(dynamicQuery);
        List<AggregateResult> classResults = courseRepository.findAll(dynamicQuery, AggregateResult.class);

        assertGroups(orderedMap("Calculus I", 60L, "Calculus II", 250L), toOrderedMap(tupleResults, "category", "count"));
        assertEquals(2, classResults.size());
        assertEquals("Calculus I", classResults.get(0).getCategory());
        assertEquals(60L, classResults.get(0).getCount());
        assertEquals("Calculus II", classResults.get(1).getCategory());
        assertEquals(250L, classResults.get(1).getCount());
    }

    /**
     * With a @JdqModel the select clause comes from the @JdqField annotations, aggregates included.
     */
    @Test
    public void jdqModelClass() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.setGroupBy(List.of("address.city"));
        dynamicQuery.setOrderBy(List.of(Pair.of("address.city", Order.DESC)));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<StudentCityCountModel> results = studentRepository.findAll(dynamicQuery, StudentCityCountModel.class);
        PresentationUtil.prettyPrint(results);

        assertEquals(List.of("San Francisco", "Phoenix", "Philadelphia", "New York", "Miami", "Los Angeles", "Houston",
                "Dallas", "Chicago", "Atlanta"), results.stream().map(StudentCityCountModel::getCity).toList());
        results.forEach(model -> assertEquals(1L, model.getStudentCount()));
    }

    @Test
    public void jdqModelRecord() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.setGroupBy(List.of("address.state"));
        dynamicQuery.setOrderBy(List.of(Pair.of("address.state", Order.ASC)));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<StudentStateCountModelRecord> results = studentRepository.findAll(dynamicQuery, StudentStateCountModelRecord.class);
        PresentationUtil.prettyPrint(results);

        assertEquals(List.of(new StudentStateCountModelRecord("AZ", 1L), new StudentStateCountModelRecord("CA", 2L),
                new StudentStateCountModelRecord("FL", 1L), new StudentStateCountModelRecord("GA", 1L),
                new StudentStateCountModelRecord("IL", 1L), new StudentStateCountModelRecord("NY", 1L),
                new StudentStateCountModelRecord("PA", 1L), new StudentStateCountModelRecord("TX", 2L)), results);
    }

    @Test
    public void jdqModelWithMultipleAggregates() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.setGroupBy(List.of("active"));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<CourseAggregateModel> results = courseRepository.findAll(dynamicQuery, CourseAggregateModel.class);
        PresentationUtil.prettyPrint(results);

        assertEquals(3, results.size());
        Map<Boolean, CourseAggregateModel> byActive = new HashMap<>();
        results.forEach(model -> byActive.put(model.getIsActive(), model));
        assertCourseStats(byActive.get(true), 4L, 184L, 46.0, 20, 60);
        assertCourseStats(byActive.get(false), 1L, 10L, 10.0, 10, 10);
        assertCourseStats(byActive.get(null), 5L, 820L, 164.0, 30, 250);
    }

    @Test
    public void jdqModelWithoutGroupBy() {
        List<DistinctStateCountModelRecord> results = studentRepository.findAll(new DynamicQuery(), DistinctStateCountModelRecord.class);

        assertEquals(List.of(new DistinctStateCountModelRecord(8L, 10L)), results);
    }

    /**
     * An aggregate inside a @JdqSubModel is applied on the joined path: [Count]id under "students" is [Count]students.id
     */
    @Test
    public void jdqModelWithAggregateInSubModel() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.setGroupBy(List.of("name"));
        dynamicQuery.setOrderBy(List.of(Pair.of("name", Order.ASC)));
        dynamicQuery.setWhere(CriteriaList.of(Criteria.of("name", CriteriaOperator.CONTAIN, "I")));
        dynamicQuery.setHaving(CriteriaList.of(Criteria.of("[Count]students.id", CriteriaOperator.GREATER_THAN, 1)));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<CourseEnrollmentModel> results = courseRepository.findAll(dynamicQuery, CourseEnrollmentModel.class);
        PresentationUtil.prettyPrint(results);

        assertEquals(List.of(new CourseEnrollmentModel("Calculus I", new CourseEnrollmentModel.Enrollment(2L)),
                new CourseEnrollmentModel("Physics I", new CourseEnrollmentModel.Enrollment(2L))), results);
    }

    // ------------------------------------------------------------------------------------------------
    // HAVING
    // ------------------------------------------------------------------------------------------------

    @Test
    public void havingCount() {
        DynamicQuery dynamicQuery = studentCountPerState();
        dynamicQuery.setHaving(CriteriaList.of(Criteria.of("[Count]id", CriteriaOperator.GREATER_THAN, 1)));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = studentRepository.findAllAsTuple(dynamicQuery);

        assertGroups(orderedMap("CA", 2L, "TX", 2L), toOrderedMap(results, "state", "studentCount"));
    }

    @Test
    public void havingSum() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("active", "isActive"));
        dynamicQuery.getSelect().add(Pair.of("[Sum]maxStudentCount", "totalCapacity"));
        dynamicQuery.setGroupBy(List.of("active"));
        dynamicQuery.setHaving(CriteriaList.of(Criteria.of("[Sum]maxStudentCount", CriteriaOperator.GREATER_THAN, 100)));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = courseRepository.findAllAsTuple(dynamicQuery);

        Map<Object, Object> expected = new HashMap<>();
        expected.put(true, 184L);
        expected.put(null, 820L);
        assertEquals(expected, toMap(results, "isActive", "totalCapacity"));
    }

    @Test
    public void havingAvg() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("active", "isActive"));
        dynamicQuery.getSelect().add(Pair.of("[Avg]maxStudentCount", "avgCapacity"));
        dynamicQuery.setGroupBy(List.of("active"));
        dynamicQuery.setHaving(CriteriaList.of(Criteria.of("[Avg]maxStudentCount", CriteriaOperator.LESS_THAN_OR_EQUAL, 46.0)));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = courseRepository.findAllAsTuple(dynamicQuery);

        Map<Object, Object> expected = new HashMap<>();
        expected.put(true, 46.0);
        expected.put(false, 10.0);
        assertEquals(expected, toMap(results, "isActive", "avgCapacity"));
    }

    /**
     * Criteria in a having list are combined with AND, the same way as where criteria.
     */
    @Test
    public void havingCriteriaAreCombinedWithAnd() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("active", "isActive"));
        dynamicQuery.getSelect().add(Pair.of("[Count]id", "courseCount"));
        dynamicQuery.setGroupBy(List.of("active"));
        dynamicQuery.setHaving(CriteriaList.of(
                Criteria.of("[Count]id", CriteriaOperator.GREATER_THAN, 1),
                Criteria.of("[Avg]maxStudentCount", CriteriaOperator.GREATER_THAN, 100.0)));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = courseRepository.findAllAsTuple(dynamicQuery);

        Map<Object, Object> expected = new HashMap<>();
        expected.put(null, 5L);
        assertEquals(expected, toMap(results, "isActive", "courseCount"));
    }

    /**
     * OR works in having like in where. A grouped field can be used next to aggregates.
     */
    @Test
    public void havingWithOr() {
        DynamicQuery dynamicQuery = studentCountPerState();
        dynamicQuery.setHaving(CriteriaList.of(
                Criteria.of("[Count]id", CriteriaOperator.GREATER_THAN, 1),
                Criteria.OR(),
                Criteria.of("address.state", CriteriaOperator.EQUAL, "NY")));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = studentRepository.findAllAsTuple(dynamicQuery);

        assertGroups(orderedMap("CA", 2L, "NY", 1L, "TX", 2L), toOrderedMap(results, "state", "studentCount"));
    }

    /**
     * having ([Count]id > 1 or address.state = 'NY') and address.state != 'TX'
     */
    @Test
    public void havingWithParentheses() {
        DynamicQuery dynamicQuery = studentCountPerState();
        dynamicQuery.setHaving(CriteriaList.of(
                Parantesis(Field("[Count]id").greaterThan(1), OR, Field("address.state").eq("NY")),
                Field("address.state").notEq("TX")));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = studentRepository.findAllAsTuple(dynamicQuery);

        assertGroups(orderedMap("CA", 2L, "NY", 1L), toOrderedMap(results, "state", "studentCount"));
    }

    /**
     * Values that arrive as text (request parameters) are converted to the type of the aggregate.
     */
    @Test
    public void havingWithTextValues() {
        DynamicQuery countQuery = studentCountPerState();
        countQuery.setHaving(CriteriaList.of(Criteria.of("[Count]id", CriteriaOperator.GREATER_THAN, "1")));

        assertGroups(orderedMap("CA", 2L, "TX", 2L),
                toOrderedMap(studentRepository.findAllAsTuple(countQuery), "state", "studentCount"));

        DynamicQuery avgQuery = new DynamicQuery();
        avgQuery.getSelect().add(Pair.of("active", "isActive"));
        avgQuery.getSelect().add(Pair.of("[Avg]maxStudentCount", "avgCapacity"));
        avgQuery.setGroupBy(List.of("active"));
        avgQuery.setHaving(CriteriaList.of(Criteria.of("[Avg]maxStudentCount", CriteriaOperator.GREATER_THAN, "50.5")));

        Map<Object, Object> expected = new HashMap<>();
        expected.put(null, 164.0);
        assertEquals(expected, toMap(courseRepository.findAllAsTuple(avgQuery), "isActive", "avgCapacity"));
    }

    /**
     * EQUAL with more than one value means "any of them", NOT_EQUAL means "none of them" (same as where).
     */
    @Test
    public void havingEqualAndNotEqualWithMultipleValues() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("active", "isActive"));
        dynamicQuery.getSelect().add(Pair.of("[Count]id", "courseCount"));
        dynamicQuery.setGroupBy(List.of("active"));

        dynamicQuery.setHaving(CriteriaList.of(Criteria.of("[Count]id", CriteriaOperator.EQUAL, 1L, 5L)));
        Map<Object, Object> expected = new HashMap<>();
        expected.put(false, 1L);
        expected.put(null, 5L);
        assertEquals(expected, toMap(courseRepository.findAllAsTuple(dynamicQuery), "isActive", "courseCount"));

        dynamicQuery.setHaving(CriteriaList.of(Criteria.of("[Count]id", CriteriaOperator.NOT_EQUAL, 4L, 5L)));
        expected = new HashMap<>();
        expected.put(false, 1L);
        assertEquals(expected, toMap(courseRepository.findAllAsTuple(dynamicQuery), "isActive", "courseCount"));
    }

    @Test
    public void havingSpecified() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("name", "studentName"));
        dynamicQuery.getSelect().add(Pair.of("[Max]address<city", "city"));
        dynamicQuery.setGroupBy(List.of("name"));

        dynamicQuery.setHaving(CriteriaList.of(Criteria.of("[Max]address<city", CriteriaOperator.SPECIFIED, false)));
        Map<Object, Object> expected = new HashMap<>();
        expected.put("Talha Dilber", null);
        assertEquals(expected, toMap(studentRepository.findAllAsTuple(dynamicQuery), "studentName", "city"));

        dynamicQuery.setHaving(CriteriaList.of(Criteria.of("[Max]address<city", CriteriaOperator.SPECIFIED, true)));
        assertEquals(10, studentRepository.findAllAsTuple(dynamicQuery).size());
    }

    /**
     * Select and having use the same join for "students". A second join would multiply the rows and double the counts.
     */
    @Test
    public void havingSharesJoinsWithSelect() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("name", "category"));
        dynamicQuery.getSelect().add(Pair.of("[Count]students.id", "count"));
        dynamicQuery.setGroupBy(List.of("name"));
        dynamicQuery.setHaving(CriteriaList.of(
                Criteria.of("[Count]students.id", CriteriaOperator.GREATER_THAN, 1),
                Criteria.of("[Min]students.name", CriteriaOperator.GREATER_THAN, "A")));
        dynamicQuery.setOrderBy(List.of(Pair.of("name", Order.ASC)));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<AggregateResult> results = courseRepository.findAll(dynamicQuery, AggregateResult.class);
        PresentationUtil.prettyPrint(results);

        assertEquals(2, results.size());
        assertEquals("Calculus I", results.get(0).getCategory());
        assertEquals(2L, results.get(0).getCount());
        assertEquals("Physics I", results.get(1).getCategory());
        assertEquals(2L, results.get(1).getCount());
    }

    // ------------------------------------------------------------------------------------------------
    // ORDER BY, paging, query builder
    // ------------------------------------------------------------------------------------------------

    @Test
    public void orderByAggregate() {
        DynamicQuery dynamicQuery = studentCountPerState();
        dynamicQuery.setOrderBy(List.of(Pair.of("[Count]id", Order.DESC), Pair.of("address.state", Order.ASC)));

        PresentationUtil.prettyPrint(dynamicQuery);
        List<Tuple> results = studentRepository.findAllAsTuple(dynamicQuery);

        assertGroups(orderedMap("CA", 2L, "TX", 2L, "AZ", 1L, "FL", 1L, "GA", 1L, "IL", 1L, "NY", 1L, "PA", 1L),
                toOrderedMap(results, "state", "studentCount"));
    }

    /**
     * The total of a paged grouped query is the number of groups, not the number of rows before grouping.
     */
    @Test
    public void pagingCountsGroups() {
        DynamicQuery dynamicQuery = studentCountPerState();
        dynamicQuery.setPageSize(3);

        dynamicQuery.setPageNumber(0);
        Page<StateCountRecord> firstPage = studentRepository.findAllAsPage(dynamicQuery, StateCountRecord.class);
        assertEquals(List.of(new StateCountRecord("AZ", 1L), new StateCountRecord("CA", 2L), new StateCountRecord("FL", 1L)), firstPage.getContent());
        assertEquals(8, firstPage.getTotalElements());
        assertEquals(3, firstPage.getTotalPages());

        dynamicQuery.setPageNumber(1);
        Page<StateCountRecord> secondPage = studentRepository.findAllAsPage(dynamicQuery, StateCountRecord.class);
        assertEquals(List.of(new StateCountRecord("GA", 1L), new StateCountRecord("IL", 1L), new StateCountRecord("NY", 1L)), secondPage.getContent());
        assertEquals(8, secondPage.getTotalElements());

        dynamicQuery.setPageNumber(2);
        Page<StateCountRecord> lastPage = studentRepository.findAllAsPage(dynamicQuery, StateCountRecord.class);
        assertEquals(List.of(new StateCountRecord("PA", 1L), new StateCountRecord("TX", 2L)), lastPage.getContent());
        assertEquals(8, lastPage.getTotalElements());
    }

    @Test
    public void pagingCountsGroupsAfterHaving() {
        DynamicQuery dynamicQuery = studentCountPerState();
        dynamicQuery.setHaving(CriteriaList.of(Criteria.of("[Count]id", CriteriaOperator.GREATER_THAN, 1)));
        dynamicQuery.setPageNumber(0);
        dynamicQuery.setPageSize(1);

        Page<Tuple> page = studentRepository.findAllAsTuplePage(dynamicQuery);

        assertGroups(orderedMap("CA", 2L), toOrderedMap(page.getContent(), "state", "studentCount"));
        assertEquals(2, page.getTotalElements());
        assertEquals(2, page.getTotalPages());
    }

    @Test
    public void queryBuilderWithGroupByAndHaving() {
        List<StateCountRecord> results = studentRepository.queryBuilder()
                .select(Select("address.state", "state"), Select("[Count]id", "studentCount"))
                .where(Field("name").notEq("Jane Smith"))
                .groupBy("address.state")
                .having(Field("[Count]id").greaterThanOrEqual(1))
                .orderBy(OrderBy("[Count]id", Order.DESC), OrderBy("address.state", Order.ASC))
                .getResult(StateCountRecord.class);

        assertEquals(List.of(new StateCountRecord("CA", 2L), new StateCountRecord("TX", 2L), new StateCountRecord("AZ", 1L),
                new StateCountRecord("FL", 1L), new StateCountRecord("GA", 1L), new StateCountRecord("NY", 1L),
                new StateCountRecord("PA", 1L)), results);

        Page<StateCountRecord> page = studentRepository.queryBuilder()
                .select(Select("address.state", "state"), Select("[Count]id", "studentCount"))
                .groupBy("address.state")
                .orderBy(OrderBy("[Count]id", Order.DESC), OrderBy("address.state", Order.ASC))
                .page(0, 2)
                .getResultAsPage(StateCountRecord.class);

        assertEquals(List.of(new StateCountRecord("CA", 2L), new StateCountRecord("TX", 2L)), page.getContent());
        assertEquals(8, page.getTotalElements());
    }

    // ------------------------------------------------------------------------------------------------
    // Invalid usage fails with a clear exception
    // ------------------------------------------------------------------------------------------------

    @Test
    public void aggregateInWhereIsRejected() {
        DynamicQuery dynamicQuery = studentCountPerState();
        dynamicQuery.setWhere(CriteriaList.of(Criteria.of("[Count]id", CriteriaOperator.GREATER_THAN, 1)));

        assertFailsWith(DynamicQueryIllegalArgumentException.class, () -> studentRepository.findAllAsTuple(dynamicQuery));
    }

    @Test
    public void aggregateInGroupByIsRejected() {
        DynamicQuery dynamicQuery = studentCountPerState();
        dynamicQuery.setGroupBy(List.of("[Count]id"));

        assertFailsWith(DynamicQueryIllegalArgumentException.class, () -> studentRepository.findAllAsTuple(dynamicQuery));
    }

    @Test
    public void unknownAggregateIsRejected() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("[Median]maxStudentCount", "median"));

        assertFailsWith(DynamicQueryIllegalArgumentException.class, () -> courseRepository.findAllAsTuple(dynamicQuery));
    }

    @Test
    public void aggregateWithoutFieldIsRejectedExceptCount() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("[Sum]", "total"));

        assertFailsWith(DynamicQueryIllegalArgumentException.class, () -> courseRepository.findAllAsTuple(dynamicQuery));
    }

    @Test
    public void unsupportedHavingOperatorIsRejected() {
        DynamicQuery dynamicQuery = studentCountPerState();
        dynamicQuery.setHaving(CriteriaList.of(Criteria.of("[Count]id", CriteriaOperator.CONTAIN, 1)));

        assertFailsWith(DynamicQueryNoAvailableOperationException.class, () -> studentRepository.findAllAsTuple(dynamicQuery));
    }

    @Test
    public void havingValueThatCanNotBeConvertedIsRejected() {
        DynamicQuery dynamicQuery = studentCountPerState();
        dynamicQuery.setHaving(CriteriaList.of(Criteria.of("[Count]id", CriteriaOperator.GREATER_THAN, "many")));

        assertFailsWith(DynamicQueryValueSerializeException.class, () -> studentRepository.findAllAsTuple(dynamicQuery));
    }

    // ------------------------------------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------------------------------------

    /**
     * select address.state as state, count(id) as studentCount ... group by address.state order by address.state
     */
    private static DynamicQuery studentCountPerState() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("address.state", "state"));
        dynamicQuery.getSelect().add(Pair.of("[Count]id", "studentCount"));
        dynamicQuery.setGroupBy(new ArrayList<>(List.of("address.state")));
        dynamicQuery.setOrderBy(new ArrayList<>(List.of(Pair.of("address.state", Order.ASC))));
        return dynamicQuery;
    }

    private static Map<Object, Object> toOrderedMap(List<Tuple> tuples, String keyAlias, String valueAlias) {
        Map<Object, Object> map = new LinkedHashMap<>();
        tuples.forEach(tuple -> assertNull(map.put(tuple.get(keyAlias), tuple.get(valueAlias)), "duplicate group: " + tuple.get(keyAlias)));
        return map;
    }

    private static Map<Object, Object> toMap(List<Tuple> tuples, String keyAlias, String valueAlias) {
        Map<Object, Object> map = new HashMap<>();
        tuples.forEach(tuple -> map.put(tuple.get(keyAlias), tuple.get(valueAlias)));
        assertEquals(tuples.size(), map.size(), "duplicate groups in result");
        return map;
    }

    private static Map<Object, Object> orderedMap(Object... keysAndValues) {
        Map<Object, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put(keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }

    /**
     * Compares groups and their order (Map.equals alone ignores the order).
     */
    private static void assertGroups(Map<Object, Object> expected, Map<Object, Object> actual) {
        assertEquals(expected, actual);
        assertEquals(new ArrayList<>(expected.keySet()), new ArrayList<>(actual.keySet()), "group order");
    }

    private static void assertCourseStats(CourseStatistics stats, Long count, Long total, Double avg, Integer min, Integer max) {
        assertNotNull(stats);
        assertEquals(count, stats.getCourseCount());
        assertEquals(total, stats.getTotalCapacity());
        assertEquals(avg, stats.getAvgCapacity());
        assertEquals(min, stats.getMinCapacity());
        assertEquals(max, stats.getMaxCapacity());
    }

    /**
     * Repository calls translate IllegalArgumentException into Spring's data access exceptions,
     * so the expected exception is searched in the cause chain.
     */
    private static void assertFailsWith(Class<? extends Throwable> expected, Executable executable) {
        Throwable thrown = assertThrows(Throwable.class, executable);
        for (Throwable current = thrown; current != null; current = current.getCause()) {
            if (expected.isInstance(current)) {
                return;
            }
        }
        fail("Expected " + expected.getSimpleName() + " in the cause chain but got: " + thrown);
    }

    // ------------------------------------------------------------------------------------------------
    // Result types
    // ------------------------------------------------------------------------------------------------

    public interface CourseStatistics {
        Long getCourseCount();

        Long getTotalCapacity();

        Double getAvgCapacity();

        Integer getMinCapacity();

        Integer getMaxCapacity();
    }

    /**
     * Plain class projection: values are set by the setter that matches the select alias
     */
    public static class CityCount {
        private String city;
        private Long studentCount;

        public String getCity() {
            return city;
        }

        public void setCity(String city) {
            this.city = city;
        }

        public Long getStudentCount() {
            return studentCount;
        }

        public void setStudentCount(Long studentCount) {
            this.studentCount = studentCount;
        }
    }

    public static class AggregateResult {
        private String category;
        private Long count;

        public String getCategory() {
            return category;
        }

        public void setCategory(String category) {
            this.category = category;
        }

        public Long getCount() {
            return count;
        }

        public void setCount(Long count) {
            this.count = count;
        }
    }

    public static class CourseStats implements CourseStatistics {
        private Boolean isActive;
        private Long courseCount;
        private Long totalCapacity;
        private Double avgCapacity;
        private Integer minCapacity;
        private Integer maxCapacity;

        public Boolean getIsActive() {
            return isActive;
        }

        public void setIsActive(Boolean isActive) {
            this.isActive = isActive;
        }

        @Override
        public Long getCourseCount() {
            return courseCount;
        }

        public void setCourseCount(Long courseCount) {
            this.courseCount = courseCount;
        }

        @Override
        public Long getTotalCapacity() {
            return totalCapacity;
        }

        public void setTotalCapacity(Long totalCapacity) {
            this.totalCapacity = totalCapacity;
        }

        @Override
        public Double getAvgCapacity() {
            return avgCapacity;
        }

        public void setAvgCapacity(Double avgCapacity) {
            this.avgCapacity = avgCapacity;
        }

        @Override
        public Integer getMinCapacity() {
            return minCapacity;
        }

        public void setMinCapacity(Integer minCapacity) {
            this.minCapacity = minCapacity;
        }

        @Override
        public Integer getMaxCapacity() {
            return maxCapacity;
        }

        public void setMaxCapacity(Integer maxCapacity) {
            this.maxCapacity = maxCapacity;
        }
    }

    /**
     * Record projection: values are passed to the canonical constructor by the select alias
     */
    public record StateCountRecord(String state, Long studentCount) {
    }

    @JdqModel
    public static class StudentCityCountModel {
        @JdqField("address.city")
        private String city;

        @JdqField("[Count]id")
        private Long studentCount;

        public String getCity() {
            return city;
        }

        public void setCity(String city) {
            this.city = city;
        }

        public Long getStudentCount() {
            return studentCount;
        }

        public void setStudentCount(Long studentCount) {
            this.studentCount = studentCount;
        }
    }

    @JdqModel
    public record StudentStateCountModelRecord(@JdqField("address.state") String state,
                                               @JdqField("[Count]id") Long studentCount) {
    }

    @JdqModel
    public record DistinctStateCountModelRecord(@JdqField("[CountDistinct]address.state") Long distinctStates,
                                                @JdqField("[Count]id") Long students) {
    }

    @JdqModel
    public static class CourseAggregateModel implements CourseStatistics {
        @JdqField("active")
        private Boolean isActive;

        @JdqField("[Count]id")
        private Long courseCount;

        @JdqField("[Sum]maxStudentCount")
        private Long totalCapacity;

        @JdqField("[Avg]maxStudentCount")
        private Double avgCapacity;

        @JdqField("[Min]maxStudentCount")
        private Integer minCapacity;

        @JdqField("[Max]maxStudentCount")
        private Integer maxCapacity;

        public Boolean getIsActive() {
            return isActive;
        }

        public void setIsActive(Boolean isActive) {
            this.isActive = isActive;
        }

        @Override
        public Long getCourseCount() {
            return courseCount;
        }

        public void setCourseCount(Long courseCount) {
            this.courseCount = courseCount;
        }

        @Override
        public Long getTotalCapacity() {
            return totalCapacity;
        }

        public void setTotalCapacity(Long totalCapacity) {
            this.totalCapacity = totalCapacity;
        }

        @Override
        public Double getAvgCapacity() {
            return avgCapacity;
        }

        public void setAvgCapacity(Double avgCapacity) {
            this.avgCapacity = avgCapacity;
        }

        @Override
        public Integer getMinCapacity() {
            return minCapacity;
        }

        public void setMinCapacity(Integer minCapacity) {
            this.minCapacity = minCapacity;
        }

        @Override
        public Integer getMaxCapacity() {
            return maxCapacity;
        }

        public void setMaxCapacity(Integer maxCapacity) {
            this.maxCapacity = maxCapacity;
        }
    }

    @JdqModel
    public record CourseEnrollmentModel(@JdqField("name") String name,
                                        @JdqSubModel("students") Enrollment enrollment) {

        @JdqModel
        public record Enrollment(@JdqField("[Count]id") Long studentCount) {
        }
    }
}
