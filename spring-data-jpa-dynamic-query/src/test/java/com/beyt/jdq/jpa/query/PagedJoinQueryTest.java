package com.beyt.jdq.jpa.query;

import com.beyt.jdq.core.model.Criteria;
import com.beyt.jdq.core.model.CriteriaList;
import com.beyt.jdq.core.model.DynamicQuery;
import com.beyt.jdq.core.model.enums.CriteriaOperator;
import com.beyt.jdq.core.model.enums.Order;
import com.beyt.jdq.jpa.BaseTestInstance;
import com.beyt.jdq.jpa.TestApplication;
import com.beyt.jdq.jpa.testenv.entity.Customer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.util.Pair;
import org.springframework.test.annotation.DirtiesContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Paging needs two queries (content and count). Both filter on a joined field here, so each query has to create
 * its own join. A join object that leaks from the content query into the count query breaks on Hibernate 7.
 * <p>
 * Test data: customer N belongs to user N, user ages are 35..42, so "user.age &gt; 36" matches customers 3..8.
 */
@SpringBootTest(classes = TestApplication.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PagedJoinQueryTest extends BaseTestInstance {

    private static CriteriaList joinedCriteria() {
        return CriteriaList.of(Criteria.of("user.age", CriteriaOperator.GREATER_THAN, 36));
    }

    @Test
    void criteriaWithPageable() {
        Page<Customer> firstPage = customerRepository.findAll(joinedCriteria(), PageRequest.of(0, 2, Sort.by("id")));
        assertEquals(toList(customer3, customer4), firstPage.getContent());
        assertEquals(6, firstPage.getTotalElements());
        assertEquals(3, firstPage.getTotalPages());

        Page<Customer> secondPage = customerRepository.findAll(joinedCriteria(), PageRequest.of(1, 2, Sort.by("id")));
        assertEquals(toList(customer5, customer6), secondPage.getContent());
        assertEquals(6, secondPage.getTotalElements());
    }

    @Test
    void dynamicQueryAsPage() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.setWhere(joinedCriteria());
        dynamicQuery.setOrderBy(List.of(Pair.of("id", Order.ASC)));
        dynamicQuery.setPageNumber(1);
        dynamicQuery.setPageSize(2);

        Page<Customer> page = customerRepository.findAllAsPage(dynamicQuery);

        assertEquals(toList(customer5, customer6), page.getContent());
        assertEquals(6, page.getTotalElements());
    }

    @Test
    void dynamicQueryAsPageOrderedByJoinedField() {
        DynamicQuery dynamicQuery = new DynamicQuery();
        dynamicQuery.setWhere(joinedCriteria());
        dynamicQuery.setOrderBy(List.of(Pair.of("user.age", Order.DESC)));
        dynamicQuery.setPageNumber(0);
        dynamicQuery.setPageSize(2);

        Page<Customer> page = customerRepository.findAllAsPage(dynamicQuery);

        assertEquals(toList(customer8, customer7), page.getContent());
        assertEquals(6, page.getTotalElements());
    }

    @Test
    void countAndConsumePartially() {
        assertEquals(6, customerRepository.count(joinedCriteria()));

        List<Customer> consumed = new ArrayList<>();
        customerRepository.consumePartially(joinedCriteria(), consumed::addAll, 4);

        consumed.sort(Comparator.comparing(Customer::getId));
        assertEquals(toList(customer3, customer4, customer5, customer6, customer7, customer8), consumed);
    }

    @SafeVarargs
    private static <T> List<T> toList(T... values) {
        return new ArrayList<>(List.of(values));
    }
}
