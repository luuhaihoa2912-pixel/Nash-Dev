package com.example.engine

import android.content.Context
import com.example.data.ProfileRepository

/**
 * Shared application-scoped dependencies so MainActivity and FloatingHudService
 * share a single Shizuku IPC binding, TurboBoostEngine, and DataStore repository.
 */
object NashAppContainer {

    @Volatile
    private var repositoryInstance: ProfileRepository? = null

    @Volatile
    private var shizukuInstance: ShizukuBridge? = null

    @Volatile
    private var boostInstance: TurboBoostEngine? = null

    fun repository(context: Context): ProfileRepository {
        return repositoryInstance ?: synchronized(this) {
            repositoryInstance ?: ProfileRepository(context.applicationContext).also {
                repositoryInstance = it
            }
        }
    }

    fun shizuku(context: Context): ShizukuBridge {
        return shizukuInstance ?: synchronized(this) {
            shizukuInstance ?: ShizukuBridge(context.applicationContext).also {
                shizukuInstance = it
            }
        }
    }

    fun turboBoost(context: Context): TurboBoostEngine {
        return boostInstance ?: synchronized(this) {
            boostInstance ?: TurboBoostEngine(
                context.applicationContext,
                shizuku(context)
            ).also { boostInstance = it }
        }
    }
}
