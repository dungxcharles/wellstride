package com.example.wellstride

import android.content.Context
import com.example.wellstride.data.AiCoachProvider
import com.example.wellstride.data.AppDatabase
import com.example.wellstride.data.GeminiCoachProvider
import com.example.wellstride.data.LocalRunRepository
import com.example.wellstride.data.OfflineRuleCoachProvider
import com.example.wellstride.data.RetrofitGeminiApiService
import com.example.wellstride.data.RunRepository
import com.example.wellstride.data.SafeAiCoachProvider
import com.example.wellstride.data.SharedPrefsUserPrefs
import com.example.wellstride.data.UserPrefs
import com.example.wellstride.service.TrackingStateHolder

/**
 * Manual DI (không Hilt/Dagger). Chỉ giữ `applicationContext` để không leak Activity.
 *
 * `TrackingStateHolder` là class thường — "singleton" đạt được vì container chỉ tạo
 * **một** instance (quyết định của Planner, không đổi về `object`).
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    val trackingStateHolder: TrackingStateHolder = TrackingStateHolder()

    val runRepository: RunRepository =
        LocalRunRepository(AppDatabase.getInstance(appContext).runDao())

    val userPrefs: UserPrefs = SharedPrefsUserPrefs(appContext)

    val aiCoachProvider: AiCoachProvider = SafeAiCoachProvider(
        primary = GeminiCoachProvider(RetrofitGeminiApiService()),
        fallback = OfflineRuleCoachProvider()
    )
}
