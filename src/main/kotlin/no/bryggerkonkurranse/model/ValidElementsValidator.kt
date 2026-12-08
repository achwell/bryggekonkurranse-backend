package no.bryggerkonkurranse.model

import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Validation
import jakarta.validation.Validator

class ValidElementsValidator : ConstraintValidator<ValidElements, Iterable<Any>?> {
    override fun isValid(
        value: Iterable<Any>?,
        context: ConstraintValidatorContext,
    ): Boolean = value == null || value.all { element -> validator.validate(element).isEmpty() }

    companion object {
        private val validator: Validator = Validation.buildDefaultValidatorFactory().validator
    }
}
