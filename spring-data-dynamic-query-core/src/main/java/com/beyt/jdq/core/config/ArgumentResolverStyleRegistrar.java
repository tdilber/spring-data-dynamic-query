package com.beyt.jdq.core.config;

import com.beyt.jdq.core.annotation.EnableDynamicQueryArgumentResolvers;
import com.beyt.jdq.core.model.enums.ArgumentResolverStyle;
import com.beyt.jdq.core.resolver.expression.ArgumentResolverSettings;
import com.beyt.jdq.core.resolver.expression.ExpressionCriteriaListArgumentResolver;
import com.beyt.jdq.core.resolver.expression.ExpressionDynamicQueryArgumentResolver;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConstructorArgumentValues;
import org.springframework.beans.factory.support.AbstractBeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.type.AnnotationMetadata;

import java.util.Map;

/**
 * Applies {@link EnableDynamicQueryArgumentResolvers#style()}.
 * <p>
 * With the default style nothing but a settings bean is registered, the original resolvers work as before. With
 * another style the expression style resolvers are registered in front of them.
 * <p>
 * The annotation can be present on more than one configuration class (it is also part of other enable annotations).
 * A style other than the default wins over the default; two different non default styles are a configuration error.
 */
public class ArgumentResolverStyleRegistrar implements ImportBeanDefinitionRegistrar {

    public static final String SETTINGS_BEAN_NAME = ArgumentResolverSettings.class.getName();

    @Override
    public void registerBeanDefinitions(AnnotationMetadata importingClassMetadata, BeanDefinitionRegistry registry) {
        ArgumentResolverStyle style = readStyle(importingClassMetadata);

        if (!registry.containsBeanDefinition(SETTINGS_BEAN_NAME)) {
            registry.registerBeanDefinition(SETTINGS_BEAN_NAME, BeanDefinitionBuilder
                    .genericBeanDefinition(ArgumentResolverSettings.class)
                    .addConstructorArgValue(style)
                    .setRole(BeanDefinition.ROLE_INFRASTRUCTURE)
                    .getBeanDefinition());
        } else {
            ConstructorArgumentValues arguments = registry.getBeanDefinition(SETTINGS_BEAN_NAME).getConstructorArgumentValues();
            ArgumentResolverStyle registered = (ArgumentResolverStyle) arguments.getIndexedArgumentValue(0, ArgumentResolverStyle.class).getValue();
            if (registered == ArgumentResolverStyle.INDEXED) {
                arguments.clear();
                arguments.addIndexedArgumentValue(0, style);
            } else if (style != ArgumentResolverStyle.INDEXED && style != registered) {
                throw new IllegalStateException("@EnableDynamicQueryArgumentResolvers is used with two different styles: "
                        + registered + " and " + style + " (found on " + importingClassMetadata.getClassName() + ")");
            }
        }

        if (style != ArgumentResolverStyle.INDEXED) {
            register(registry, ExpressionCriteriaListArgumentResolver.class);
            register(registry, ExpressionDynamicQueryArgumentResolver.class);
            register(registry, ExpressionArgumentResolversConfig.class);
        }
    }

    private static ArgumentResolverStyle readStyle(AnnotationMetadata metadata) {
        // A directly declared annotation is preferred over one that is part of another annotation
        Map<String, Object> attributes = metadata.getAnnotationAttributes(EnableDynamicQueryArgumentResolvers.class.getName());
        Object style = attributes == null ? null : attributes.get("style");
        if (style instanceof ArgumentResolverStyle) {
            return (ArgumentResolverStyle) style;
        }
        return style == null ? ArgumentResolverStyle.INDEXED : ArgumentResolverStyle.valueOf(style.toString());
    }

    private static void register(BeanDefinitionRegistry registry, Class<?> beanClass) {
        if (registry.containsBeanDefinition(beanClass.getName())) {
            return;
        }
        registry.registerBeanDefinition(beanClass.getName(), BeanDefinitionBuilder
                .genericBeanDefinition(beanClass)
                .setAutowireMode(AbstractBeanDefinition.AUTOWIRE_CONSTRUCTOR)
                .setRole(BeanDefinition.ROLE_INFRASTRUCTURE)
                .getBeanDefinition());
    }
}
