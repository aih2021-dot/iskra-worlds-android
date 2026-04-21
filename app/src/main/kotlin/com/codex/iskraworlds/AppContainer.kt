package com.codex.iskraworlds

import android.content.Context
import com.codex.iskraworlds.data.AppSettingsRepository
import com.codex.iskraworlds.data.LeaderboardRepository
import com.codex.iskraworlds.engine.LevelFactory

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val settingsRepository = AppSettingsRepository(appContext)
    val leaderboardRepository = LeaderboardRepository(appContext)
    val levels = LevelFactory.createCampaign()
}
