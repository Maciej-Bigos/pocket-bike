package com.example.pocketbike.data

import com.example.pocketbike.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

object SupabaseModule {
    const val TABLE_BIKES = "bikes"
    const val TABLE_REPAIRS = "repairs"
    const val TABLE_INVOICES = "invoices"

    const val BUCKET_BIKE_PHOTOS = "bike-photos"
    const val BUCKET_INVOICES_PDF = "invoices-pdf"

    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_ANON_KEY
        ) {
            install(Auth)
            install(Postgrest)
            install(Storage)
        }
    }
}
