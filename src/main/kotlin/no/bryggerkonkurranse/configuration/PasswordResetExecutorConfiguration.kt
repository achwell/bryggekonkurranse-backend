package no.bryggerkonkurranse.configuration

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableAsync
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
import java.util.concurrent.ThreadPoolExecutor

@Configuration
@EnableAsync
class PasswordResetExecutorConfiguration {
    @Bean
    fun passwordResetExecutor() =
        ThreadPoolTaskExecutor().apply {
            corePoolSize = 2
            maxPoolSize = 2
            queueCapacity = 100
            setThreadNamePrefix("password-reset-")
            setRejectedExecutionHandler(ThreadPoolExecutor.DiscardPolicy())
        }
}
