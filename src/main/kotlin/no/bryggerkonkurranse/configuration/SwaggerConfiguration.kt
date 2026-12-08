package no.bryggerkonkurranse.configuration

import io.swagger.v3.oas.models.Operation
import io.swagger.v3.oas.models.PathItem
import io.swagger.v3.oas.models.media.Content
import io.swagger.v3.oas.models.media.MediaType
import io.swagger.v3.oas.models.media.ObjectSchema
import io.swagger.v3.oas.models.media.StringSchema
import io.swagger.v3.oas.models.parameters.RequestBody
import io.swagger.v3.oas.models.responses.ApiResponse
import io.swagger.v3.oas.models.responses.ApiResponses
import jakarta.servlet.http.HttpServletRequest
import org.springdoc.core.customizers.OpenApiCustomizer
import org.springdoc.core.properties.SwaggerUiConfigProperties
import org.springdoc.core.properties.SwaggerUiOAuthProperties
import org.springdoc.core.providers.ObjectMapperProvider
import org.springdoc.webmvc.ui.SwaggerIndexPageTransformer
import org.springdoc.webmvc.ui.SwaggerIndexTransformer
import org.springdoc.webmvc.ui.SwaggerWelcomeCommon
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.io.ClassPathResource
import org.springframework.core.io.Resource
import org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED_VALUE
import org.springframework.web.servlet.resource.ResourceTransformerChain
import org.springframework.web.servlet.resource.TransformedResource

@Configuration(proxyBeanMethods = false)
class SwaggerConfiguration {
    @Bean
    fun swaggerSessionEndpoints(): OpenApiCustomizer =
        OpenApiCustomizer { api ->
            // Spring Security handles these endpoints outside Spring MVC.
            val credentials =
                ObjectSchema()
                    .addProperty("email", StringSchema().format("email"))
                    .addProperty("password", StringSchema().format("password"))
                    .required(listOf("email", "password"))
            val login =
                Operation()
                    .operationId("login")
                    .addTagsItem("auth-resource")
                    .summary("Logg inn med lokal konto")
                    .description("E-postadresse og passord oppretter en nettlesersesjon som brukes av de neste kallene fra Swagger UI.")
                    .requestBody(
                        RequestBody().required(true).content(
                            Content().addMediaType(APPLICATION_FORM_URLENCODED_VALUE, MediaType().schema(credentials)),
                        ),
                    ).responses(
                        ApiResponses()
                            .addApiResponse("204", ApiResponse().description("Innlogget"))
                            .addApiResponse("401", ApiResponse().description("Feil e-postadresse eller passord")),
                    )
            val logout =
                Operation()
                    .operationId("logout")
                    .addTagsItem("auth-resource")
                    .summary("Logg ut")
                    .responses(ApiResponses().addApiResponse("204", ApiResponse().description("Utlogget")))
            api.path("${AUTH_V1_PATH}/login", PathItem().post(login))
            api.path("${AUTH_V1_PATH}/logout", PathItem().post(logout))
        }

    @Bean
    fun swaggerSessionTransformer(
        ui: SwaggerUiConfigProperties,
        oauth: SwaggerUiOAuthProperties,
        welcome: SwaggerWelcomeCommon,
        mapper: ObjectMapperProvider,
    ): SwaggerIndexTransformer =
        object : SwaggerIndexPageTransformer(ui, oauth, welcome, mapper) {
            private val interceptor =
                ClassPathResource("swagger/session-request-interceptor.js")
                    .getContentAsString(Charsets.UTF_8)
                    .trim()

            override fun transform(
                request: HttpServletRequest,
                resource: Resource,
                transformerChain: ResourceTransformerChain,
            ): Resource {
                val transformed = super.transform(request, resource, transformerChain)
                if (resource.filename != "swagger-initializer.js") return transformed

                val initializer = transformed.getContentAsString(Charsets.UTF_8)
                val optionsStart = "SwaggerUIBundle({"
                check(optionsStart in initializer) { "Swagger UI initializer does not expose bundle options" }
                return TransformedResource(
                    resource,
                    initializer
                        .replaceFirst(optionsStart, "$optionsStart\n    requestInterceptor: $interceptor,")
                        .toByteArray(Charsets.UTF_8),
                )
            }
        }
}
