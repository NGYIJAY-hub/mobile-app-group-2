package com.example.umdisasteralert

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.umdisasteralert.data.remote.SupabaseClient
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SupabaseConnectionTest {

    // Test 1: Check BuildConfig

    @Test
    fun testBuildConfig() {

        assertTrue(
            "Supabase URL is missing",
            BuildConfig.SUPABASE_URL
                .startsWith("https://")
        )

        assertTrue(
            "Publishable key is missing",
            BuildConfig.SUPABASE_PUBLISHABLE_KEY
                .startsWith("sb_publishable_")
        )
    }

    // Test 2: Check SupabaseClient connection

    @Test
    fun testSupabaseClientConnection() = runBlocking {

        val connected = SupabaseClient.testConnection()

        assertTrue(
            "SupabaseClient connection failed",
            connected
        )
    }

    // Test 3: Check authentication endpoint

    @Test
    fun testAuthenticationEndpoint() = runBlocking {

        val response = SupabaseClient.get(
            "/auth/v1/settings"
        )

        val result = JSONObject(response)

        assertTrue(
            "Authentication settings unavailable",
            result.has("external")
        )
    }
}