package com.beyt.jdq.jpa.repository;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.data.jpa.repository.query.JpaQueryMethodFactory;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertTrue;

class JpaDynamicQueryRepositoryFactoryBeanTest {

    /**
     * The nullable annotation on this autowired setter is not documentation only: Spring reads it and treats the
     * dependency as optional. Without it the repositories fail to start when no JpaQueryMethodFactory bean exists.
     */
    @Test
    void queryMethodFactoryIsAnOptionalDependency() throws NoSuchMethodException {
        Method setter = JpaDynamicQueryRepositoryFactoryBean.class.getMethod("setQueryMethodFactory", JpaQueryMethodFactory.class);

        assertTrue(new MethodParameter(setter, 0).isOptional());
    }
}
