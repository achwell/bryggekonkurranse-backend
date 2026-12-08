package no.bryggerkonkurranse.configuration

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.module.kotlin.KotlinFeature
import tools.jackson.module.kotlin.KotlinModule

@Configuration
class JacksonConfiguration {
    @Bean
    fun kotlinNullCollectionsCustomizer() =
        JsonMapperBuilderCustomizer { builder ->
            builder.addModule(
                KotlinModule
                    .Builder()
                    .enable(KotlinFeature.NullToEmptyCollection)
                    .enable(KotlinFeature.NullToEmptyMap)
                    .enable(KotlinFeature.StrictNullChecks)
                    .build(),
            )
        }
}
