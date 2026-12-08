package no.bryggerkonkurranse.configuration

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.core.JsonParser
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.deser.jdk.NumberDeserializers.DoubleDeserializer
import tools.jackson.databind.module.SimpleModule

@Configuration(proxyBeanMethods = false)
class JsonNumbers {
    @Bean
    fun finiteDoubleModule(): SimpleModule =
        SimpleModule().apply {
            addDeserializer(Double::class.javaObjectType, FiniteDoubleDeserializer(Double::class.javaObjectType, null))
            addDeserializer(Double::class.java, FiniteDoubleDeserializer(Double::class.java, 0.0))
        }

    // Reject non-finite values before numeric bean validation.
    private class FiniteDoubleDeserializer(
        type: Class<Double>,
        default: Double?,
    ) : DoubleDeserializer(type, default) {
        override fun deserialize(
            parser: JsonParser,
            context: DeserializationContext,
        ): Double? {
            val value = super.deserialize(parser, context)
            if (value == null || value.isFinite()) return value
            return context.reportInputMismatch(this, "Expected a finite number")
        }
    }
}
