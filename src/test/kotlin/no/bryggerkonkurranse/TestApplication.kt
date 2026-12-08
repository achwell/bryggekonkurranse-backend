package no.bryggerkonkurranse

import org.springframework.boot.SpringApplication
import org.springframework.context.ConfigurableApplicationContext

internal fun startTestApplication(
    database: String,
    schemaMode: String = "create-drop",
    vararg options: String,
): ConfigurableApplicationContext =
    SpringApplication.run(
        BryggerkonkurranseApplication::class.java,
        "--spring.config.location=classpath:/application.yaml",
        "--spring.profiles.active=test",
        "--spring.datasource.url=jdbc:h2:mem:$database;MODE=MariaDB",
        "--spring.datasource.driver-class-name=org.h2.Driver",
        "--spring.datasource.username=sa",
        "--spring.datasource.password=",
        "--spring.jpa.hibernate.ddl-auto=$schemaMode",
        "--spring.liquibase.enabled=false",
        "--app.public-url=http://localhost",
        "--app.password-reset.from=",
        "--server.port=-1",
        *options,
    )
