package com.example.data.remote

import com.example.data.model.AccountSettingsState
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.time.Instant

object CloudSettingsRepository {
    private val adapter = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
        .adapter(AccountSettingsState::class.java)
    private val writeMutex = Mutex()

    suspend fun load(userId: String): Result<AccountSettingsState?> =
        SupabaseClient.select(
            "user_settings",
            "select=settings&user_id=eq.$userId&limit=1"
        ).mapCatching { rows ->
            val settings = rows.optJSONObject(0)?.optJSONObject("settings") ?: return@mapCatching null
            adapter.fromJson(settings.toString())
        }

    suspend fun save(userId: String, settings: AccountSettingsState): Result<Unit> =
        writeMutex.withLock {
            val payload = JSONObject()
                .put("user_id", userId)
                .put("settings", JSONObject(adapter.toJson(settings)))
            val existing = SupabaseClient.select(
                "user_settings",
                "select=user_id&user_id=eq.$userId&limit=1"
            )
            existing.fold(
                onSuccess = { rows ->
                    if (rows.length() == 0) {
                        SupabaseClient.insert("user_settings", payload).map { Unit }
                    } else {
                        SupabaseClient.update(
                            "user_settings",
                            "user_id=eq.$userId",
                            JSONObject()
                                .put("settings", payload.getJSONObject("settings"))
                                .put("updated_at", Instant.now().toString())
                        ).map { Unit }
                    }
                },
                onFailure = { Result.failure(it) }
            )
        }
}
