package com.securityexpress.patrol

import android.content.Context

object OfficerSync {
    /**
     * Pull approved homes for this officer patrol phone
     * (station primary/backup or home P1/P2 override) and refresh the local cache.
     */
    fun syncNow(context: Context): Result<Int> {
        val app = context.applicationContext
        return try {
            val patrolPhone = OfficerSettings.getPatrolPhone(app)
            val response = OfficerApiClient.fetchHomes(
                baseUrl = BuildConfig.OFFICER_API_BASE_URL,
                apiKey = BuildConfig.OFFICER_API_KEY,
                patrolPhone = patrolPhone
            )
            val previousById = HomeDirectory.load(app).associateBy { it.deviceId }
            val homes = response.homes.map { remote ->
                val previous = previousById[remote.deviceId]
                val cachedPath = when {
                    remote.gatePhotoUrl.isNullOrBlank() -> null
                    previous?.gatePhotoUrl == remote.gatePhotoUrl &&
                        GatePhotoStore.exists(previous.gateImagePath) -> previous.gateImagePath
                    else -> GatePhotoStore.saveFromUrl(app, remote.deviceId, remote.gatePhotoUrl)
                }
                remote.copy(
                    gateImagePath = cachedPath,
                    gateImageRes = if (GatePhotoStore.exists(cachedPath)) {
                        0
                    } else {
                        HomeDirectory.getGatePhotoById(remote.deviceId)
                    }
                )
            }
            HomeDirectory.replaceAll(app, homes)
            HomeDirectory.setLastSyncSuccess(app, System.currentTimeMillis())
            Result.success(homes.size)
        } catch (e: Exception) {
            val message = e.message?.takeIf { it.isNotBlank() } ?: "Sync failed"
            HomeDirectory.setLastSyncError(app, message)
            Result.failure(e)
        }
    }
}
