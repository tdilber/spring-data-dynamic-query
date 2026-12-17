package com.beyt.jdq.jpa.query;

import com.beyt.jdq.core.model.DynamicQuery;
import com.beyt.jdq.core.model.annotation.JdqField;
import com.beyt.jdq.core.model.annotation.JdqModel;
import com.beyt.jdq.core.model.annotation.JdqSubModel;
import com.beyt.jdq.core.model.enums.Order;
import com.beyt.jdq.core.model.exception.DynamicQueryIllegalArgumentException;
import com.beyt.jdq.jpa.BaseTestInstance;
import com.beyt.jdq.jpa.TestApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.function.Executable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.util.Pair;
import org.springframework.test.annotation.DirtiesContext;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A row that can not be mapped to the result type fails the query with a message that names the problem.
 * It must never be dropped from the result silently.
 */
@SpringBootTest(classes = TestApplication.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ResultMappingErrorTest extends BaseTestInstance {

    private static DynamicQuery capacityPerCourse() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("name", "category"));
        dynamicQuery.getSelect().add(Pair.of("[Sum]maxStudentCount", "count"));
        dynamicQuery.setGroupBy(List.of("name"));
        return dynamicQuery;
    }

    @Test
    void setterTypeMismatchFails() {
        DynamicQueryIllegalArgumentException exception = assertFailsWithMappingError(
                () -> courseRepository.findAll(capacityPerCourse(), IntegerCountClass.class));

        assertTrue(exception.getMessage().contains(IntegerCountClass.class.getName()), exception.getMessage());
        assertTrue(exception.getMessage().contains("setCount(java.lang.Integer)"), exception.getMessage());
        assertTrue(exception.getMessage().contains("java.lang.Long"), exception.getMessage());
    }

    @Test
    void recordComponentTypeMismatchFails() {
        DynamicQueryIllegalArgumentException exception = assertFailsWithMappingError(
                () -> courseRepository.findAll(capacityPerCourse(), IntegerCountRecord.class));

        assertTrue(exception.getMessage().contains("'count' is java.lang.Integer but the selected value is java.lang.Long"), exception.getMessage());
    }

    /**
     * Five of the ten courses have active = null. Mapping them to a primitive boolean used to return the other
     * five rows without any error.
     */
    @Test
    void nullForPrimitiveFailsInsteadOfDroppingRows() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.getSelect().add(Pair.of("name", "name"));
        dynamicQuery.getSelect().add(Pair.of("active", "active"));

        DynamicQueryIllegalArgumentException exception = assertFailsWithMappingError(
                () -> courseRepository.findAll(dynamicQuery, PrimitiveActiveRecord.class));

        assertTrue(exception.getMessage().contains("'active' is boolean but the selected value is null"), exception.getMessage());
    }

    @Test
    void classWithoutNoArgConstructorFails() {
        DynamicQueryIllegalArgumentException exception = assertFailsWithMappingError(
                () -> courseRepository.findAll(capacityPerCourse(), NoDefaultConstructorClass.class));

        assertTrue(exception.getMessage().contains("public no-arg constructor"), exception.getMessage());
    }

    /**
     * A left joined sub model without a row has only null columns. When it can not be created from nulls
     * (its constructor rejects a null id here) the sub model is null, the row itself stays in the result.
     */
    @Test
    void leftJoinedSubModelWithoutRowIsNull() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.setOrderBy(List.of(Pair.of("name", Order.ASC)));

        List<StudentWithAddress> students = studentRepository.findAll(dynamicQuery, StudentWithAddress.class);

        assertEquals(11, students.size());
        Map<String, StudentWithAddress> byName = students.stream().collect(Collectors.toMap(StudentWithAddress::name, student -> student));
        assertNull(byName.get("Talha Dilber").address());
        assertEquals("New York", byName.get("John Doe").address().city());
        assertTrue(byName.get("John Doe").address().id() > 0);
    }

    private static DynamicQueryIllegalArgumentException assertFailsWithMappingError(Executable executable) {
        Throwable thrown = assertThrows(Throwable.class, executable);
        for (Throwable current = thrown; current != null; current = current.getCause()) {
            if (current instanceof DynamicQueryIllegalArgumentException exception) {
                return exception;
            }
        }
        return fail("Expected DynamicQueryIllegalArgumentException in the cause chain but got: " + thrown);
    }

    public static class IntegerCountClass {
        private String category;
        private Integer count;

        public String getCategory() {
            return category;
        }

        public void setCategory(String category) {
            this.category = category;
        }

        public Integer getCount() {
            return count;
        }

        public void setCount(Integer count) {
            this.count = count;
        }
    }

    public record IntegerCountRecord(String category, Integer count) {
    }

    public record PrimitiveActiveRecord(String name, boolean active) {
    }

    public static class NoDefaultConstructorClass {
        private final String category;

        public NoDefaultConstructorClass(String category) {
            this.category = category;
        }

        public String getCategory() {
            return category;
        }
    }

    @JdqModel
    public record StudentWithAddress(@JdqField("name") String name,
                                     @JdqSubModel AddressPart address) {
    }

    @JdqModel
    public record AddressPart(@JdqField("address<id") Long id,
                              @JdqField("address<city") String city) {
        public AddressPart {
            Objects.requireNonNull(id, "an address always has an id");
        }
    }
}
