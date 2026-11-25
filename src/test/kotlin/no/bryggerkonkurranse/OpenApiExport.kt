package no.bryggerkonkurranse

import java.nio.file.Files
import java.nio.file.Path
import org.springframework.boot.SpringApplication
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext

object OpenApiExport {
    @JvmStatic
    fun main(args: Array<String>) {
        val output = Path.of(args.single()).toAbsolutePath()
        SpringApplication.run(
            BryggerkonkurranseApplication::class.java,
            "--spring.config.location=classpath:/application.yaml",
            "--spring.profiles.active=openapi-export",
            "--spring.datasource.url=jdbc:h2:mem:openapi",
            "--spring.datasource.driver-class-name=org.h2.Driver",
            "--spring.datasource.username=sa",
            "--spring.datasource.password=",
            "--spring.jpa.hibernate.ddl-auto=none",
            "--spring.liquibase.enabled=false",
            "--springdoc.api-docs.enabled=true",
            "--springdoc.api-docs.path=/v3/api-docs",
            "--server.port=-1",
        ).use { context ->
            val response = MockMvcBuilders.webAppContextSetup(context as WebApplicationContext)
                .build()
                .perform(get("/v3/api-docs"))
                .andReturn()
                .response
            check(response.status == 200) { "OpenAPI-export failed with HTTP ${response.status}" }
            Files.createDirectories(output.parent)
            Files.write(output, response.contentAsByteArray)
            println("OpenAPI exported to $output")
        }
    }
}
