package io.papertrail.identity;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.access.prepost.PreAuthorize;

/** For endpoints that show whole case files, see {@link CurrentUser#isCaseStaff()}. */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("@signedInUser.get().isCaseStaff()")
public @interface CaseStaffOnly {}
