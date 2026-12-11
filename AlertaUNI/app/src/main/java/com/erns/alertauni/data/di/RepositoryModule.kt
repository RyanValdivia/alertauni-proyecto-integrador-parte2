package com.erns.alertauni.data.di

import com.erns.alertauni.BuildConfig
import com.erns.alertauni.data.demo.DemoNotificationRepository
import com.erns.alertauni.data.demo.FakeAccountRepository
import com.erns.alertauni.data.demo.FakeAnnounceRepository
import com.erns.alertauni.data.demo.FakeAuthRepository
import com.erns.alertauni.data.demo.FakeCommentRepository
import com.erns.alertauni.data.demo.FakeContactRepository
import com.erns.alertauni.data.demo.FakeCourseRepository
import com.erns.alertauni.data.demo.FakePostRepository
import com.erns.alertauni.data.demo.FakeStudentRepository
import com.erns.alertauni.data.repository.AccountRepository
import com.erns.alertauni.data.repository.AccountRepositoryImpl
import com.erns.alertauni.data.repository.AnnounceRepository
import com.erns.alertauni.data.repository.AnnounceRepositoryImpl
import com.erns.alertauni.data.repository.AuthRepository
import com.erns.alertauni.data.repository.AuthRepositoryImpl
import com.erns.alertauni.data.repository.CommentRepository
import com.erns.alertauni.data.repository.CommentRepositoryImpl
import com.erns.alertauni.data.repository.ContactRepository
import com.erns.alertauni.data.repository.ContactRepositoryImpl
import com.erns.alertauni.data.repository.CourseRepository
import com.erns.alertauni.data.repository.CourseRepositoryImpl
import com.erns.alertauni.data.repository.NotificationRepository
import com.erns.alertauni.data.repository.NotificationRepositoryImpl
import com.erns.alertauni.data.repository.PostRepository
import com.erns.alertauni.data.repository.PostRepositoryImpl
import com.erns.alertauni.data.repository.StudentRepository
import com.erns.alertauni.data.repository.StudentRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

/**
 * Elige la fuente de datos al arrancar:
 *  - Con SUPABASE_URL y SUPABASE_ANON_KEY en local.properties -> repositorios reales (Edge Functions de Supabase).
 *  - Sin ellas -> repositorios demo en memoria (sin backend), para poder ejecutar la app sin credenciales.
 */
@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    private val useBackend: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    @Provides @Singleton
    fun providePostRepository(real: Provider<PostRepositoryImpl>, fake: Provider<FakePostRepository>): PostRepository =
        if (useBackend) real.get() else fake.get()

    @Provides @Singleton
    fun provideCommentRepository(real: Provider<CommentRepositoryImpl>, fake: Provider<FakeCommentRepository>): CommentRepository =
        if (useBackend) real.get() else fake.get()

    @Provides @Singleton
    fun provideAuthRepository(real: Provider<AuthRepositoryImpl>, fake: Provider<FakeAuthRepository>): AuthRepository =
        if (useBackend) real.get() else fake.get()

    @Provides @Singleton
    fun provideAccountRepository(real: Provider<AccountRepositoryImpl>, fake: Provider<FakeAccountRepository>): AccountRepository =
        if (useBackend) real.get() else fake.get()

    @Provides @Singleton
    fun provideCourseRepository(real: Provider<CourseRepositoryImpl>, fake: Provider<FakeCourseRepository>): CourseRepository =
        if (useBackend) real.get() else fake.get()

    @Provides @Singleton
    fun provideStudentRepository(real: Provider<StudentRepositoryImpl>, fake: Provider<FakeStudentRepository>): StudentRepository =
        if (useBackend) real.get() else fake.get()

    @Provides @Singleton
    fun provideContactRepository(real: Provider<ContactRepositoryImpl>, fake: Provider<FakeContactRepository>): ContactRepository =
        if (useBackend) real.get() else fake.get()

    @Provides @Singleton
    fun provideAnnounceRepository(real: Provider<AnnounceRepositoryImpl>, fake: Provider<FakeAnnounceRepository>): AnnounceRepository =
        if (useBackend) real.get() else fake.get()

    @Provides @Singleton
    fun provideNotificationRepository(real: Provider<NotificationRepositoryImpl>, fake: Provider<DemoNotificationRepository>): NotificationRepository =
        if (useBackend) real.get() else fake.get()
}
