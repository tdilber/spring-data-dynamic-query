package com.beyt.jdq.core.resolver.expression;

import com.beyt.jdq.core.model.enums.ArgumentResolverStyle;

/**
 * Holds the style chosen with
 * {@link com.beyt.jdq.core.annotation.EnableDynamicQueryArgumentResolvers#style()}.
 */
public class ArgumentResolverSettings {

    private final ArgumentResolverStyle style;

    public ArgumentResolverSettings(ArgumentResolverStyle style) {
        this.style = style;
    }

    public ArgumentResolverStyle getStyle() {
        return style;
    }
}
