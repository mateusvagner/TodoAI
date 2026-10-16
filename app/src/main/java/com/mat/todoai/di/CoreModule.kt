package com.mat.todoai.di

import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Singleton
import java.time.Clock

@Module
@Configuration
@ComponentScan("com.mat.todoai.core")
class CoreModule {
    // Injected wherever "today" matters (system prompt, tests swap it).
    @Singleton
    fun clock(): Clock = Clock.systemDefaultZone()
}
