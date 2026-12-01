package app.sparebirds.di

import app.sparebirds.push.NoopPushRegistrar
import app.sparebirds.push.PushRegistrar
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    /** Outlives screens: used to finish an action resumed after the sign-in gate. */
    @Provides @Singleton @AppScope
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class PushModule {
    // Seam for FCM: swap NoopPushRegistrar for an FCM-backed one when push lands.
    @Binds abstract fun pushRegistrar(impl: NoopPushRegistrar): PushRegistrar
}
