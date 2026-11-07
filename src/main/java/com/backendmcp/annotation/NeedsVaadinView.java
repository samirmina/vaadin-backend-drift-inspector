package com.backendmcp.annotation;

import java.lang.annotation.*;

@Target({ElementType.METHOD, ElementType.TYPE, ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface NeedsVaadinView {
    /**
     * Reason why this element needs a Vaadin view.
     * Useful for documentation and prioritization.
     */
    String value() default "";
    
    /**
     * Priority of the UI implementation.
     */
    Priority priority() default Priority.MEDIUM;
    
    enum Priority {
        CRITICAL, HIGH, MEDIUM, LOW
    }
}
