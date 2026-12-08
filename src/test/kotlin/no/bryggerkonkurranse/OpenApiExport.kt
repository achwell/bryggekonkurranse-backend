package no.bryggerkonkurranse

import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.nio.file.Files
import java.nio.file.Path

object OpenApiExport {
    @JvmStatic
    fun main(args: Array<String>) {
        val output = Path.of(args.single()).toAbsolutePath()
        startTestApplication(
            "openapi",
            "none",
            "--springdoc.api-docs.enabled=true",
            "--springdoc.api-docs.path=/v3/api-docs",
        ).use { context ->
            val response =
                MockMvcBuilders
                    .webAppContextSetup(context as WebApplicationContext)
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
