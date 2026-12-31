package de.clio.features.settings.statistics

public enum class StatisticsTimeRange {
  LAST_7_DAYS,
  LAST_30_DAYS,
  YEAR,
  ALL,
}

public data class StatisticsViewState(
  val isLoading: Boolean = false,
  val hasAnyData: Boolean = false,
  val todayKpi: KpiDuration = KpiDuration.Zero,
  val last7DaysKpi: KpiDuration = KpiDuration.Zero,
  val totalKpi: KpiDuration = KpiDuration.Zero,
  val selectedRange: StatisticsTimeRange = StatisticsTimeRange.LAST_7_DAYS,
  val availableYears: List<Int> = emptyList(),
  val selectedYear: Int = 2026,
  val rangeScopeLabel: String = "",
  val drilldownScopeLabel: String? = null,
  val trendBars: List<TrendBarItem> = emptyList(),
  val selectedTrendIndex: Int? = null,
  val selectedTrendDetail: String = "",
  val rangeTotalFormatted: String = "",
  val rangeAverageFormatted: String = "",
  val trendAxisTicks: List<String> = emptyList(),
  val hourlyBars: List<HourBarItem> = emptyList(),
  val selectedHour: Int? = null,
  val selectedHourDetail: String? = null,
  val bookStats: List<BookStatItem> = emptyList(),
  val showClearDialog: Boolean = false,
) {

  public data class KpiDuration(
    val primaryValue: String,
    val primaryUnit: KpiUnit,
    val secondaryValue: String? = null,
    val secondaryUnit: KpiUnit? = null,
    val totalSeconds: Long = 0L,
  ) {
    public companion object {
      public val Zero: KpiDuration = KpiDuration(
        primaryValue = "0",
        primaryUnit = KpiUnit.MINUTE_SHORT,
        totalSeconds = 0L,
      )
    }
  }

  public enum class KpiUnit {
    HOUR_SHORT,
    HOURS,
    MINUTE_SHORT,
    SECOND_SHORT,
  }

  public data class TrendBarItem(
    val key: String,
    val axisLabel: String,
    val detailLabel: String,
    val shortScopeLabel: String,
    val totalSeconds: Long,
    val formattedDuration: String,
    val heightFraction: Float,
    val isHighlightedAccent: Boolean = false,
  )

  public data class HourBarItem(
    val hour: Int,
    val totalSeconds: Long,
    val heightFraction: Float,
    val sharePercent: Int = 0,
    val detailLabel: String,
  )

  public data class BookStatItem(
    val bookTitle: String,
    val coverUrl: String? = null,
    val formattedDuration: String,
    val totalSeconds: Long,
    val progressFraction: Float,
  )
}
