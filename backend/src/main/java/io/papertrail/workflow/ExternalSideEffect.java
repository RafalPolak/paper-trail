package io.papertrail.workflow;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a delegate that does something a rollback can't undo, such as sending an email. The build
 * fails if a model uses one in a service task that isn't marked "Asynchronous before" (ADR-005).
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ExternalSideEffect {}
