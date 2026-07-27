package com.alchera.indoor_fire.util.validator;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Constraint(validatedBy = ClientNameValidator.class)
@Target({ ElementType.FIELD, ElementType.METHOD })
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidName {
  String message() default "Invalid name format. The name must start with 'A', followed by a 5-digit postal code and a sequence number.";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};
}