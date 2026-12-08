package no.bryggerkonkurranse.model

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Validation
import jakarta.validation.Validator
import kotlin.reflect.KClass

@Target(AnnotationTarget.FIELD, AnnotationTarget.PROPERTY_GETTER, AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [ValidElementsValidator::class])
annotation class ValidElements(
    val message: String = "contains an invalid element",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out jakarta.validation.Payload>> = [],
)

class ValidElementsValidator : ConstraintValidator<ValidElements, Iterable<Any>?> {
    override fun isValid(value: Iterable<Any>?, context: ConstraintValidatorContext): Boolean =
        value == null || value.all { element -> validator.validate(element).isEmpty() }

    companion object {
        private val validator: Validator = Validation.buildDefaultValidatorFactory().validator
    }
}
