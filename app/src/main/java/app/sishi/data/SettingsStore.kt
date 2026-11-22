package app.sishi.data

import android.content.Context
import app.sishi.SishiApp
import app.sishi.data.db.ModeSettings
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged

/** Compatibility facade. Business settings live in the active mode's Room transaction. */
object SettingsStore {
    val fontPercentages = listOf(80, 90, 100, 125, 150)
    const val FONT_STANDARD = 100
    const val DEFAULT_BASE_SP = 27
    internal fun migratedFontPercent(value: Int): Int =
        if (value == 200) 150 else value.takeIf { it in fontPercentages } ?: FONT_STANDARD
    internal fun migratedBaseSp(value: Int): Int =
        if (value == 26) DEFAULT_BASE_SP else value.takeIf { it in 8..60 } ?: DEFAULT_BASE_SP
    private fun session(context: Context) = (context.applicationContext as SishiApp).container.session
    private fun update(context: Context, change: (ModeSettings) -> ModeSettings) {
        val s = session(context)
        val token = s.state.value
        val before = s.settings.value
        s.scope.launch {
            try {
                s.updateSettings(token, change)
                val after = change(before)
                if (after.widgetFontPercent != before.widgetFontPercent || after.widgetBaseSp != before.widgetBaseSp) {
                    app.sishi.data.log.AppLog.i("TodayWidgetFont", "字号设置变更 mode=${token.mode} percent ${before.widgetFontPercent}->${after.widgetFontPercent} baseSp ${before.widgetBaseSp}->${after.widgetBaseSp}")
                }
                app.sishi.widget.TodayWidgetUpdater.refresh(context, "设置变化")
                app.sishi.data.backup.AutoBackup.schedule(context)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { s.error.value = e.message ?: "设置保存失败" }
        }
    }
    fun widgetFontLevel(context: Context) = session(context).settings.value.widgetFontPercent
    fun setRecordScoring(context: Context, enabled: Boolean) = update(context) { it.copy(recordScoringEnabled = enabled) }
    fun setSlotScoreLimit(context: Context, enabled: Boolean) = update(context) { it.copy(singleSlotScoreLimitEnabled = enabled) }
    fun widgetBaseSp(context: Context) = session(context).settings.value.widgetBaseSp
    fun nightBelongsToPrevious(context: Context) = session(context).settings.value.nightBelongsToPrevious
    fun widgetFontLevelFlow(context: Context) = session(context).settings.map { it.widgetFontPercent }.distinctUntilChanged()
    fun widgetBaseSpFlow(context: Context) = session(context).settings.map { it.widgetBaseSp }.distinctUntilChanged()
    fun nightOwnershipFlow(context: Context) = session(context).settings.map { it.nightBelongsToPrevious }.distinctUntilChanged()
    fun setWidgetFontLevel(context: Context, level: Int) { require(level in fontPercentages); update(context) { it.copy(widgetFontPercent = level) } }
    fun setWidgetBaseSp(context: Context, baseSp: Int) { require(baseSp in 8..60); update(context) { it.copy(widgetBaseSp = baseSp) } }
    fun setNightBelongsToPrevious(context: Context, value: Boolean) = update(context) { it.copy(nightBelongsToPrevious = value) }
    fun setAdvanceSlotHighlight(context: Context, enabled: Boolean) = update(context) { it.copy(advanceSlotHighlight = enabled) }
    fun priorityHighlight(context: Context) = session(context).settings.value.priorityHighlight
    fun priorityHighlightFlow(context: Context) = session(context).settings.map { it.priorityHighlight }.distinctUntilChanged()
    fun setPriorityHighlight(context: Context, value: String) { require(value in listOf("GREEN", "ORANGE")); update(context) { it.copy(priorityHighlight = value) } }
    fun developerEnabled(context: Context): Boolean = session(context).device.getBoolean("developer_enabled",
        context.getSharedPreferences("sishi_prefs", Context.MODE_PRIVATE).getBoolean("developer_enabled", false))
    fun setDeveloperEnabled(context: Context, enabled: Boolean) { session(context).device.edit().putBoolean("developer_enabled", enabled).apply() }
    fun fontSp(standardSp: Int, percent: Int, baseSp: Int = DEFAULT_BASE_SP): Float {
        require(percent in fontPercentages); require(baseSp in 8..60)
        return standardSp * (baseSp / 26f) * (percent / 100f)
    }
}
