package com.erns.alertauni.data.di

import com.erns.alertauni.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.realtime.Realtime
import javax.inject.Singleton


@Module
@InstallIn(SingletonComponent::class)
object SupabaseModule {

    @Provides
    @Singleton
    fun provideSupabaseClient(): SupabaseClient {
        return createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_ANON_KEY
        ) {
//            install(Postgrest)
            httpEngine = io.ktor.client.engine.okhttp.OkHttp.create()
            install(Functions) // Add this for Edge Functions
            install(Auth)
            install(Realtime)
        }
    }

//    @Provides
//    @Singleton
//    fun providePostgrest(client: SupabaseClient): Postgrest = client.postgrest
}