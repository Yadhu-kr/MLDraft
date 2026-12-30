package com.draftforge.mlcounter

import android.app.Application
import android.content.Context
import com.draftforge.mlcounter.data.repository.MlbbRepository
import com.draftforge.mlcounter.data.repository.UserPreferencesRepository
import com.draftforge.mlcounter.data.sync.CloudSyncManager

class AppContainer(context: Context) {
    val mlbbRepository = MlbbRepository(context.applicationContext)
    val preferencesRepository = UserPreferencesRepository(context.applicationContext)
    val cloudSyncManager = CloudSyncManager(context.applicationContext)
}

class DraftForgeApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
