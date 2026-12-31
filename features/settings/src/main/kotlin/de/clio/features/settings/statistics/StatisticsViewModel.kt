package de.clio.features.settings.statistics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import de.clio.core.common.AppLocaleHelper
import de.clio.core.common.DispatcherProvider
import de.clio.core.common.MainScope
import de.clio.core.data.HourlyListeningStatistic
import de.clio.core.data.ListeningStatistic
import de.clio.core.data.StatisticsDashboard
import de.clio.core.data.repo.ListeningStatisticRepository
import de.clio.navigation.Navigator
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

public class StatisticsViewModel internal constructor(
  private val navigator: Navigator,
  private val statisticRepo: ListeningStatisticRepository,
  dispatcherProvider: DispatcherProvider,
  private val todayProvider: () -> LocalDate,
) {

  @Inject
  public constructor(
    navigator: Navigator,
    statisticRepo: ListeningStatisticRepository,
    dispatcherProvider: DispatcherProvider,
  ) : this(navigator, statisticRepo, dispatcherProvider, { LocalDate.now() })

  private val scope = MainScope(dispatcherProvider)
  private val _viewEffects = Channel<StatisticsViewEffect>(Channel.BUFFERED)
  public val viewEffects = _viewEffects.receiveAsFlow()

  private var selectedRangeState by mutableStateOf(StatisticsTimeRange.LAST_7_DAYS)
  private var selectedYearState by mutableIntStateOf(todayProvider().year)
  private var selectedTrendIndexOverride by mutableStateOf<Int?>(null)
  private var selectedHourOverride by mutableStateOf<Int?>(null)
  private var showClearDialogState by mutableStateOf(false)

  public fun selectRange(range: StatisticsTimeRange) {
    if (selectedRangeState != range) {
      selectedRangeState = range
      selectedTrendIndexOverride = null
      selectedHourOverride = null
    }
  }

  public fun selectYear(year: Int) {
    if (selectedYearState != year) {
      selectedYearState = year
      selectedTrendIndexOverride = null
      selectedHourOverride = null
    }
  }

  public fun selectTrendBar(
    index: Int,
    toggleIfSame: Boolean = true,
  ) {
    if (toggleIfSame && selectedTrendIndexOverride == index) {
      selectedTrendIndexOverride = null
    } else {
      selectedTrendIndexOverride = index
    }
    selectedHourOverride = null
  }

  public fun clearTrendSelection() {
    if (selectedTrendIndexOverride != null) {
      selectedTrendIndexOverride = null
      selectedHourOverride = null
    }
  }

  public fun selectHour(
    hour: Int,
    toggleIfSame: Boolean = true,
  ) {
    if (hour in 0..23) {
      selectedHourOverride = if (toggleIfSame && selectedHourOverride == hour) null else hour
    }
  }

  public fun close() {
    navigator.goBack()
  }

  public fun onClearClick() {
    showClearDialogState = true
  }

  public fun onDismissClearDialog() {
    showClearDialogState = false
  }

  public fun onConfirmClear() {
    showClearDialogState = false
    scope.launch {
      statisticRepo.clearStatistics()
      selectedTrendIndexOverride = null
      selectedHourOverride = null
    }
  }

  @Composable
  public fun viewState(): StatisticsViewState {
    val localeVersion by AppLocaleHelper.localeVersion.collectAsState()
    val dashboard: StatisticsDashboard? by remember {
      statisticRepo.getStatisticsDashboard()
    }.collectAsState()

    val currentDashboard = dashboard ?: return StatisticsViewState(isLoading = true)

    val today = remember { todayProvider() }
    val range = selectedRangeState
    val records = currentDashboard.records
    val hourlyRecords = currentDashboard.hourlyRecords

    val availableYears = remember(records, hourlyRecords, today) {
      buildSet {
        add(today.year)
        records.forEach { r ->
          r.yearMonth.substringBefore('-').toIntOrNull()?.let(::add)
        }
        hourlyRecords.forEach { h ->
          h.date.substringBefore('-').toIntOrNull()?.let(::add)
        }
      }.sortedDescending()
    }

    val effectiveYear = if (selectedYearState in availableYears) {
      selectedYearState
    } else {
      availableYears.firstOrNull() ?: today.year
    }

    val rangeScopeLabel = when (range) {
      StatisticsTimeRange.LAST_7_DAYS -> AppLocaleHelper.pick("近 7 天", "Last 7 days")
      StatisticsTimeRange.LAST_30_DAYS -> AppLocaleHelper.pick("近 30 天", "Last 30 days")
      StatisticsTimeRange.YEAR -> AppLocaleHelper.pick("${effectiveYear} 年", "$effectiveYear")
      StatisticsTimeRange.ALL -> AppLocaleHelper.pick("全部", "All time")
    }

    // 1. Trend bars + X-axis ticks
    val trendResult = remember(records, range, effectiveYear, today, localeVersion) {
      buildTrendBars(
        records = records,
        range = range,
        selectedYear = effectiveYear,
        today = today,
      )
    }
    val trendBars = trendResult.bars
    val selectedTrendIndex = selectedTrendIndexOverride
      ?.takeIf { trendBars.isNotEmpty() }
      ?.coerceIn(0, trendBars.lastIndex)
    val selectedTrendBar = selectedTrendIndex?.let { trendBars.getOrNull(it) }
    val selectedTrendDetail = if (selectedTrendBar != null) {
      "${selectedTrendBar.detailLabel} · ${selectedTrendBar.formattedDuration}"
    } else {
      ""
    }
    val rangeTotalSeconds = trendBars.sumOf { it.totalSeconds }
    val rangeAverageFormatted = computeDailyAverageFormatted(
      range = range,
      rangeTotalSeconds = rangeTotalSeconds,
      selectedYear = effectiveYear,
      today = today,
    )
    val drilldownKey = selectedTrendBar?.key
    val drilldownScopeLabel = selectedTrendBar?.shortScopeLabel

    // 2. Linked 24-hour distribution (clean bars by default; tap/drag a bar to reveal share % & duration)
    val filteredHourly = remember(hourlyRecords, range, effectiveYear, today, drilldownKey) {
      filterHourlyByScope(
        hourlyRecords = hourlyRecords,
        range = range,
        selectedYear = effectiveYear,
        today = today,
        drilldownKey = drilldownKey,
      )
    }
    val hourlyBars = remember(filteredHourly, localeVersion) {
      buildHourlyBars(filteredHourly)
    }
    val selectedHour = selectedHourOverride
    val selectedHourDetail = selectedHour?.let { hour ->
      hourlyBars.getOrNull(hour)?.detailLabel
    }

    // 3. Linked book duration ranking (whole range by default, or drilled down to tapped trend bar)
    val bookStats = remember(records, range, effectiveYear, today, drilldownKey, localeVersion) {
      buildBookRanking(
        records = records,
        range = range,
        selectedYear = effectiveYear,
        today = today,
        drilldownKey = drilldownKey,
      )
    }

    val hasAnyData = currentDashboard.totalSeconds > 0L || records.isNotEmpty() || hourlyRecords.isNotEmpty()

    return StatisticsViewState(
      isLoading = false,
      hasAnyData = hasAnyData,
      todayKpi = formatKpiDuration(currentDashboard.todaySeconds, compactHoursThreshold = 100L),
      last7DaysKpi = formatKpiDuration(currentDashboard.last7DaysSeconds, compactHoursThreshold = 100L),
      totalKpi = formatKpiDuration(currentDashboard.totalSeconds, compactHoursThreshold = 10L),
      selectedRange = range,
      availableYears = availableYears,
      selectedYear = effectiveYear,
      rangeScopeLabel = rangeScopeLabel,
      drilldownScopeLabel = drilldownScopeLabel,
      trendBars = trendBars,
      selectedTrendIndex = selectedTrendIndex,
      selectedTrendDetail = selectedTrendDetail,
      rangeTotalFormatted = formatChineseDuration(rangeTotalSeconds),
      rangeAverageFormatted = rangeAverageFormatted,
      trendAxisTicks = trendResult.axisTicks,
      hourlyBars = hourlyBars,
      selectedHour = selectedHour,
      selectedHourDetail = selectedHourDetail,
      bookStats = bookStats,
      showClearDialog = showClearDialogState,
    )
  }

  private data class TrendBuildResult(
    val bars: List<StatisticsViewState.TrendBarItem>,
    val axisTicks: List<String>,
  )

  private fun buildTrendBars(
    records: List<ListeningStatistic>,
    range: StatisticsTimeRange,
    selectedYear: Int,
    today: LocalDate,
  ): TrendBuildResult {
    return when (range) {
      StatisticsTimeRange.LAST_7_DAYS -> {
        val byDay = records
          .filter { it.day != null }
          .groupBy { it.day!! }
          .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
        val dates = (6L downTo 0L).map { today.minusDays(it) }
        val maxSec = dates.maxOfOrNull { byDay[it.format(DAY_FMT)] ?: 0L }?.coerceAtLeast(1L) ?: 1L
        val bars = dates.map { date ->
          val key = date.format(DAY_FMT)
          val secs = byDay[key] ?: 0L
          val axisLabel = if (date == today) {
            AppLocaleHelper.pick("今", "Today")
          } else {
            AppLocaleHelper.pick(chineseWeekdayShort(date.dayOfWeek), englishWeekdayShort(date.dayOfWeek))
          }
          val detailLabel = AppLocaleHelper.pick(
            "${date.monthValue} 月 ${date.dayOfMonth} 日 周${chineseWeekdayShort(date.dayOfWeek)}",
            "${englishMonthShort(date.monthValue)} ${date.dayOfMonth} (${englishWeekdayShort(date.dayOfWeek)})",
          )
          val shortScopeLabel = if (date == today) {
            AppLocaleHelper.pick("今天", "Today")
          } else {
            AppLocaleHelper.pick(
              "${date.monthValue} 月 ${date.dayOfMonth} 日",
              "${englishMonthShort(date.monthValue)} ${date.dayOfMonth}",
            )
          }
          StatisticsViewState.TrendBarItem(
            key = key,
            axisLabel = axisLabel,
            detailLabel = detailLabel,
            shortScopeLabel = shortScopeLabel,
            totalSeconds = secs,
            formattedDuration = formatChineseDuration(secs),
            heightFraction = if (secs > 0L) (secs.toFloat() / maxSec.toFloat()).coerceIn(0.10f, 1f) else 0f,
            isHighlightedAccent = date == today,
          )
        }
        TrendBuildResult(bars = bars, axisTicks = emptyList())
      }

      StatisticsTimeRange.LAST_30_DAYS -> {
        val byDay = records
          .filter { it.day != null }
          .groupBy { it.day!! }
          .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
        val dates = (29L downTo 0L).map { today.minusDays(it) }
        val maxSec = dates.maxOfOrNull { byDay[it.format(DAY_FMT)] ?: 0L }?.coerceAtLeast(1L) ?: 1L
        val bars = dates.map { date ->
          val key = date.format(DAY_FMT)
          val secs = byDay[key] ?: 0L
          val detailLabel = AppLocaleHelper.pick(
            "${date.monthValue} 月 ${date.dayOfMonth} 日 周${chineseWeekdayShort(date.dayOfWeek)}",
            "${englishMonthShort(date.monthValue)} ${date.dayOfMonth} (${englishWeekdayShort(date.dayOfWeek)})",
          )
          val shortScopeLabel = if (date == today) {
            AppLocaleHelper.pick("今天", "Today")
          } else {
            AppLocaleHelper.pick(
              "${date.monthValue} 月 ${date.dayOfMonth} 日",
              "${englishMonthShort(date.monthValue)} ${date.dayOfMonth}",
            )
          }
          StatisticsViewState.TrendBarItem(
            key = key,
            axisLabel = "",
            detailLabel = detailLabel,
            shortScopeLabel = shortScopeLabel,
            totalSeconds = secs,
            formattedDuration = formatChineseDuration(secs),
            heightFraction = if (secs > 0L) (secs.toFloat() / maxSec.toFloat()).coerceIn(0.08f, 1f) else 0f,
            isHighlightedAccent = date == today,
          )
        }
        val ticks = listOf(
          "${dates.first().monthValue}/${dates.first().dayOfMonth}",
          "${dates[10].monthValue}/${dates[10].dayOfMonth}",
          "${dates[20].monthValue}/${dates[20].dayOfMonth}",
          AppLocaleHelper.pick("今", "Today"),
        )
        TrendBuildResult(bars = bars, axisTicks = ticks)
      }

      StatisticsTimeRange.YEAR -> {
        val yearPrefix = "$selectedYear-"
        val byMonth = records
          .filter { it.yearMonth.startsWith(yearPrefix) }
          .groupBy { it.yearMonth.substringAfter('-').toIntOrNull() ?: 0 }
          .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
        val maxSec = (1..12).maxOfOrNull { byMonth[it] ?: 0L }?.coerceAtLeast(1L) ?: 1L
        val bars = (1..12).map { month ->
          val secs = byMonth[month] ?: 0L
          val monthLabel = AppLocaleHelper.pick(
            "${selectedYear} 年 $month 月",
            "${englishMonthShort(month)} $selectedYear",
          )
          StatisticsViewState.TrendBarItem(
            key = "$selectedYear-${month.toString().padStart(2, '0')}",
            axisLabel = "$month",
            detailLabel = monthLabel,
            shortScopeLabel = monthLabel,
            totalSeconds = secs,
            formattedDuration = formatChineseDuration(secs),
            heightFraction = if (secs > 0L) (secs.toFloat() / maxSec.toFloat()).coerceIn(0.08f, 1f) else 0f,
            isHighlightedAccent = selectedYear == today.year && month == today.monthValue,
          )
        }
        TrendBuildResult(bars = bars, axisTicks = emptyList())
      }

      StatisticsTimeRange.ALL -> {
        val byYear = records
          .groupBy { it.yearMonth.substringBefore('-') }
          .filterKeys { it.length == 4 && it.toIntOrNull() != null }
          .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }

        if (byYear.size >= 2) {
          val years = byYear.keys.mapNotNull { it.toIntOrNull() }.sorted()
          val maxSec = years.maxOfOrNull { byYear[it.toString()] ?: 0L }?.coerceAtLeast(1L) ?: 1L
          val bars = years.map { year ->
            val secs = byYear[year.toString()] ?: 0L
            val yearLabel = AppLocaleHelper.pick("${year} 年", "$year")
            StatisticsViewState.TrendBarItem(
              key = year.toString(),
              axisLabel = "$year",
              detailLabel = yearLabel,
              shortScopeLabel = yearLabel,
              totalSeconds = secs,
              formattedDuration = formatChineseDuration(secs),
              heightFraction = if (secs > 0L) (secs.toFloat() / maxSec.toFloat()).coerceIn(0.10f, 1f) else 0f,
              isHighlightedAccent = year == today.year,
            )
          }
          TrendBuildResult(bars = bars, axisTicks = emptyList())
        } else {
          // Single year or empty: show the last 12 months ending at current month
          val byYearMonth = records
            .groupBy { it.yearMonth }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
          val currentYm = YearMonth.from(today)
          val months = (11L downTo 0L).map { currentYm.minusMonths(it) }
          val maxSec = months.maxOfOrNull { byYearMonth[it.format(YM_FMT)] ?: 0L }?.coerceAtLeast(1L) ?: 1L
          val bars = months.map { ym ->
            val key = ym.format(YM_FMT)
            val secs = byYearMonth[key] ?: 0L
            val ymLabel = AppLocaleHelper.pick(
              "${ym.year} 年 ${ym.monthValue} 月",
              "${englishMonthShort(ym.monthValue)} ${ym.year}",
            )
            StatisticsViewState.TrendBarItem(
              key = key,
              axisLabel = "${ym.monthValue}",
              detailLabel = ymLabel,
              shortScopeLabel = ymLabel,
              totalSeconds = secs,
              formattedDuration = formatChineseDuration(secs),
              heightFraction = if (secs > 0L) (secs.toFloat() / maxSec.toFloat()).coerceIn(0.08f, 1f) else 0f,
              isHighlightedAccent = ym == currentYm,
            )
          }
          TrendBuildResult(bars = bars, axisTicks = emptyList())
        }
      }
    }
  }

  private fun filterHourlyByScope(
    hourlyRecords: List<HourlyListeningStatistic>,
    range: StatisticsTimeRange,
    selectedYear: Int,
    today: LocalDate,
    drilldownKey: String?,
  ): List<HourlyListeningStatistic> {
    if (drilldownKey != null) {
      return when (drilldownKey.length) {
        10 -> hourlyRecords.filter { it.date == drilldownKey }
        7 -> hourlyRecords.filter { it.date.startsWith("$drilldownKey-") }
        4 -> hourlyRecords.filter { it.date.startsWith("$drilldownKey-") }
        else -> hourlyRecords
      }
    }
    val todayStr = today.format(DAY_FMT)
    return when (range) {
      StatisticsTimeRange.LAST_7_DAYS -> {
        val start = today.minusDays(6).format(DAY_FMT)
        hourlyRecords.filter { it.date in start..todayStr }
      }
      StatisticsTimeRange.LAST_30_DAYS -> {
        val start = today.minusDays(29).format(DAY_FMT)
        hourlyRecords.filter { it.date in start..todayStr }
      }
      StatisticsTimeRange.YEAR -> {
        val prefix = "$selectedYear-"
        hourlyRecords.filter { it.date.startsWith(prefix) }
      }
      StatisticsTimeRange.ALL -> hourlyRecords
    }
  }

  private fun computeDailyAverageFormatted(
    range: StatisticsTimeRange,
    rangeTotalSeconds: Long,
    selectedYear: Int,
    today: LocalDate,
  ): String {
    if (rangeTotalSeconds <= 0L) return ""
    val divisorDays = when (range) {
      StatisticsTimeRange.LAST_7_DAYS -> 7L
      StatisticsTimeRange.LAST_30_DAYS -> 30L
      StatisticsTimeRange.YEAR -> if (selectedYear == today.year) {
        today.dayOfYear.toLong().coerceAtLeast(1L)
      } else {
        Year.of(selectedYear).length().toLong()
      }
      StatisticsTimeRange.ALL -> return ""
    }
    val avgSeconds = rangeTotalSeconds / divisorDays
    return if (avgSeconds > 0L) formatChineseDuration(avgSeconds) else ""
  }

  private fun buildHourlyBars(
    hourlyRecords: List<HourlyListeningStatistic>,
  ): List<StatisticsViewState.HourBarItem> {
    val totals = LongArray(24)
    for (record in hourlyRecords) {
      if (record.hour in 0..23 && record.durationSeconds > 0L) {
        totals[record.hour] += record.durationSeconds
      }
    }
    val sumSec = totals.sum()
    val maxSec = totals.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    return (0..23).map { hour ->
      val secs = totals[hour]
      val sharePercent = if (sumSec > 0L && secs > 0L) {
        ((secs * 100.0) / sumSec).roundToInt().coerceIn(1, 100)
      } else {
        0
      }
      val detailLabel = if (secs > 0L) {
        AppLocaleHelper.pick(
          "${hour}时 · 占 ${sharePercent}%（${formatHourlyDuration(secs)}）",
          "${hour}:00 · ${sharePercent}% (${formatHourlyDuration(secs)})",
        )
      } else {
        AppLocaleHelper.pick("${hour}时 · 暂无", "${hour}:00 · No data")
      }
      StatisticsViewState.HourBarItem(
        hour = hour,
        totalSeconds = secs,
        heightFraction = if (secs > 0L) (secs.toFloat() / maxSec.toFloat()).coerceIn(0.12f, 1f) else 0f,
        sharePercent = sharePercent,
        detailLabel = detailLabel,
      )
    }
  }

  private fun buildBookRanking(
    records: List<ListeningStatistic>,
    range: StatisticsTimeRange,
    selectedYear: Int,
    today: LocalDate,
    drilldownKey: String?,
  ): List<StatisticsViewState.BookStatItem> {
    val filtered = if (drilldownKey != null) {
      when (drilldownKey.length) {
        10 -> records.filter { it.day == drilldownKey }
        7 -> records.filter { it.yearMonth == drilldownKey }
        4 -> records.filter { it.yearMonth.startsWith("$drilldownKey-") }
        else -> records
      }
    } else {
      val todayStr = today.format(DAY_FMT)
      when (range) {
        StatisticsTimeRange.LAST_7_DAYS -> {
          val start = today.minusDays(6).format(DAY_FMT)
          records.filter { it.day != null && it.day in start..todayStr }
        }
        StatisticsTimeRange.LAST_30_DAYS -> {
          val start = today.minusDays(29).format(DAY_FMT)
          records.filter { it.day != null && it.day in start..todayStr }
        }
        StatisticsTimeRange.YEAR -> {
          val prefix = "$selectedYear-"
          records.filter { it.yearMonth.startsWith(prefix) }
        }
        StatisticsTimeRange.ALL -> records
      }
    }

    val grouped = filtered
      .groupBy { it.bookTitle }
      .map { (title, list) ->
        val totalSecs = list.sumOf { it.durationSeconds }
        val coverUrl = list.firstNotNullOfOrNull { it.coverUrl?.takeIf(String::isNotBlank) }
        Triple(title, coverUrl, totalSecs)
      }
      .filter { it.third > 0L }
      .sortedByDescending { it.third }

    val maxSec = grouped.firstOrNull()?.third?.coerceAtLeast(1L) ?: 1L
    return grouped.map { (title, coverUrl, totalSecs) ->
      StatisticsViewState.BookStatItem(
        bookTitle = title,
        coverUrl = coverUrl,
        formattedDuration = formatChineseDuration(totalSecs),
        totalSeconds = totalSecs,
        progressFraction = (totalSecs.toFloat() / maxSec.toFloat()).coerceIn(0.05f, 1f),
      )
    }
  }

  public companion object {
    private val DAY_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val YM_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    internal fun chineseWeekdayShort(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
      DayOfWeek.MONDAY -> "一"
      DayOfWeek.TUESDAY -> "二"
      DayOfWeek.WEDNESDAY -> "三"
      DayOfWeek.THURSDAY -> "四"
      DayOfWeek.FRIDAY -> "五"
      DayOfWeek.SATURDAY -> "六"
      DayOfWeek.SUNDAY -> "日"
    }

    internal fun englishWeekdayShort(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
      DayOfWeek.MONDAY -> "Mon"
      DayOfWeek.TUESDAY -> "Tue"
      DayOfWeek.WEDNESDAY -> "Wed"
      DayOfWeek.THURSDAY -> "Thu"
      DayOfWeek.FRIDAY -> "Fri"
      DayOfWeek.SATURDAY -> "Sat"
      DayOfWeek.SUNDAY -> "Sun"
    }

    internal fun englishMonthShort(month: Int): String = when (month) {
      1 -> "Jan"
      2 -> "Feb"
      3 -> "Mar"
      4 -> "Apr"
      5 -> "May"
      6 -> "Jun"
      7 -> "Jul"
      8 -> "Aug"
      9 -> "Sep"
      10 -> "Oct"
      11 -> "Nov"
      12 -> "Dec"
      else -> month.toString()
    }

    internal fun formatKpiDuration(
      totalSeconds: Long,
      compactHoursThreshold: Long,
    ): StatisticsViewState.KpiDuration {
      if (totalSeconds <= 0L) return StatisticsViewState.KpiDuration.Zero
      if (totalSeconds < 60L) {
        return StatisticsViewState.KpiDuration(
          primaryValue = totalSeconds.toString(),
          primaryUnit = StatisticsViewState.KpiUnit.SECOND_SHORT,
          totalSeconds = totalSeconds,
        )
      }
      val totalMinutes = totalSeconds / 60L
      val hours = totalMinutes / 60L
      val minutes = totalMinutes % 60L
      return when {
        hours >= compactHoursThreshold -> StatisticsViewState.KpiDuration(
          primaryValue = hours.toString(),
          primaryUnit = StatisticsViewState.KpiUnit.HOURS,
          totalSeconds = totalSeconds,
        )
        hours > 0L && minutes > 0L -> StatisticsViewState.KpiDuration(
          primaryValue = hours.toString(),
          primaryUnit = StatisticsViewState.KpiUnit.HOUR_SHORT,
          secondaryValue = minutes.toString(),
          secondaryUnit = StatisticsViewState.KpiUnit.MINUTE_SHORT,
          totalSeconds = totalSeconds,
        )
        hours > 0L -> StatisticsViewState.KpiDuration(
          primaryValue = hours.toString(),
          primaryUnit = StatisticsViewState.KpiUnit.HOURS,
          totalSeconds = totalSeconds,
        )
        else -> StatisticsViewState.KpiDuration(
          primaryValue = minutes.toString(),
          primaryUnit = StatisticsViewState.KpiUnit.MINUTE_SHORT,
          totalSeconds = totalSeconds,
        )
      }
    }

    internal fun formatChineseDuration(totalSeconds: Long): String {
      if (totalSeconds <= 0L) return AppLocaleHelper.pick("0 分", "0m")
      if (totalSeconds < 60L) return AppLocaleHelper.pick("$totalSeconds 秒", "${totalSeconds}s")
      val totalMinutes = totalSeconds / 60L
      val hours = totalMinutes / 60L
      val minutes = totalMinutes % 60L
      return when {
        hours > 0L && minutes > 0L -> AppLocaleHelper.pick("$hours 时 $minutes 分", "${hours}h ${minutes}m")
        hours > 0L -> AppLocaleHelper.pick("$hours 小时", "${hours}h")
        else -> AppLocaleHelper.pick("$minutes 分钟", "${minutes}m")
      }
    }

    internal fun formatHourlyDuration(totalSeconds: Long): String {
      return formatChineseDuration(totalSeconds)
    }
  }
}
