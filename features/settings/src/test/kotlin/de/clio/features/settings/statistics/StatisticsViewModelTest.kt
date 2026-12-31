package de.clio.features.settings.statistics

import app.cash.molecule.RecompositionMode
import app.cash.molecule.launchMolecule
import app.cash.turbine.test
import de.clio.core.common.DispatcherProvider
import de.clio.core.data.HourlyListeningStatistic
import de.clio.core.data.ListeningStatistic
import de.clio.core.data.StatisticsDashboard
import de.clio.core.data.repo.ListeningStatisticRepository
import de.clio.navigation.Navigator
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatisticsViewModelTest {

  private val scope = TestScope()
  private val fixedToday = LocalDate.of(2026, 12, 25)
  private val navigator = mockk<Navigator> {
    every { goBack() } just Runs
  }

  private val dashboardFlow = MutableStateFlow<StatisticsDashboard?>(
    StatisticsDashboard(
      totalSeconds = 18_000L, // 5h total
      todaySeconds = 5_400L, // 1h 30m today
      last7DaysSeconds = 9_000L, // 2h 30m last 7d
      records = listOf(
        ListeningStatistic(1L, null, "晚明", "2026-12", "2026-12-25", 5_400L, "file:///wanming.png"),
        ListeningStatistic(2L, null, "三岛由纪夫传", "2026-12", "2026-12-22", 3_600L, null),
        ListeningStatistic(3L, null, "人类简史", "2025-10", null, 9_000L, null),
      ),
      hourlyRecords = listOf(
        HourlyListeningStatistic(1L, "2026-12-25", 22, 3_600L),
        HourlyListeningStatistic(2L, "2026-12-25", 8, 1_800L),
        HourlyListeningStatistic(3L, "2026-12-22", 19, 3_600L),
        HourlyListeningStatistic(4L, "2025-10-05", 14, 7_200L),
      ),
    ),
  )

  private val statisticRepo = mockk<ListeningStatisticRepository> {
    every { getStatisticsDashboard() } returns dashboardFlow
    coEvery { clearStatistics() } just Runs
  }

  private val viewModel = StatisticsViewModel(
    navigator = navigator,
    statisticRepo = statisticRepo,
    dispatcherProvider = DispatcherProvider(scope.coroutineContext, scope.coroutineContext, scope.coroutineContext),
    todayProvider = { fixedToday },
  )

  @Test
  fun `viewState computes fixed KPIs and links trend hourly and book stats across ranges`() = scope.runTest {
    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.viewState()
    }.test {
      val initial = awaitItem()
      assertFalse(initial.isLoading)
      assertTrue(initial.hasAnyData)
      assertEquals("1", initial.todayKpi.primaryValue)
      assertEquals("30", initial.todayKpi.secondaryValue)
      assertEquals("2", initial.last7DaysKpi.primaryValue)
      assertEquals("30", initial.last7DaysKpi.secondaryValue)
      assertEquals("5", initial.totalKpi.primaryValue)

      // Default LAST_7_DAYS: whole period mode (no bar locked, pure 24h bars with no text selected)
      assertEquals(StatisticsTimeRange.LAST_7_DAYS, initial.selectedRange)
      assertNull(initial.selectedTrendIndex)
      assertNull(initial.drilldownScopeLabel)
      assertNull(initial.selectedHour)
      assertNull(initial.selectedHourDetail)
      assertEquals("近 7 天", initial.rangeScopeLabel)
      assertEquals("21 分钟", initial.rangeAverageFormatted)
      assertEquals(7, initial.trendBars.size)
      assertEquals("今", initial.trendBars.last().axisLabel)
      assertEquals(listOf("晚明", "三岛由纪夫传"), initial.bookStats.map { it.bookTitle })

      // Switch to ALL: legacy 2025 book appears; 24h still stays quiet until tapped
      viewModel.selectRange(StatisticsTimeRange.ALL)
      val allState = awaitItem()
      assertEquals(StatisticsTimeRange.ALL, allState.selectedRange)
      assertEquals(listOf("2025", "2026"), allState.trendBars.map { it.axisLabel })
      assertNull(allState.selectedHour)
      assertEquals(7_200L, allState.hourlyBars[14].totalSeconds)
      assertEquals(listOf("人类简史", "晚明", "三岛由纪夫传"), allState.bookStats.map { it.bookTitle })

      // Switch to YEAR (2026) and select 2025
      viewModel.selectRange(StatisticsTimeRange.YEAR)
      val year2026 = awaitItem()
      assertEquals(12, year2026.trendBars.size)
      assertEquals(2026, year2026.selectedYear)
      assertEquals(listOf("晚明", "三岛由纪夫传"), year2026.bookStats.map { it.bookTitle })

      viewModel.selectYear(2025)
      val year2025 = awaitItem()
      assertEquals(2025, year2025.selectedYear)
      assertEquals(listOf("人类简史"), year2025.bookStats.map { it.bookTitle })
      assertEquals(100, year2025.hourlyBars[14].sharePercent)
    }
  }

  @Test
  fun `tapping trend bar drills down hourly and book stats and tapping again restores full period`() = scope.runTest {
    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.viewState()
    }.test {
      val initial = awaitItem()
      assertNull(initial.selectedTrendIndex)
      assertEquals(listOf("晚明", "三岛由纪夫传"), initial.bookStats.map { it.bookTitle })

      // Index 3 in LAST_7_DAYS ending 2026-12-25 is 2026-12-22
      viewModel.selectTrendBar(3)
      val drilled = awaitItem()
      assertEquals(3, drilled.selectedTrendIndex)
      assertEquals("12 月 22 日", drilled.drilldownScopeLabel)
      assertNull(drilled.selectedHour)
      assertEquals(100, drilled.hourlyBars[19].sharePercent)
      assertEquals(listOf("三岛由纪夫传"), drilled.bookStats.map { it.bookTitle })

      // Tap the same bar again -> clears drill-down back to full 7-day range
      viewModel.selectTrendBar(3)
      val restored = awaitItem()
      assertNull(restored.selectedTrendIndex)
      assertNull(restored.drilldownScopeLabel)
      assertEquals(listOf("晚明", "三岛由纪夫传"), restored.bookStats.map { it.bookTitle })

      // Tap an hour -> shows share % & duration; tap same hour again -> returns to quiet pure bars
      viewModel.selectHour(8)
      val hourSelected = awaitItem()
      assertEquals(8, hourSelected.selectedHour)
      assertEquals("8时 · 占 20%（30 分钟）", hourSelected.selectedHourDetail)

      viewModel.selectHour(8)
      val hourCleared = awaitItem()
      assertNull(hourCleared.selectedHour)
      assertNull(hourCleared.selectedHourDetail)
    }
  }

  @Test
  fun `segmented duration formatting distinguishes seconds minutes and hours`() {
    // Sub-minute shows exact seconds
    assertEquals("0 分", StatisticsViewModel.formatChineseDuration(0L))
    assertEquals("42 秒", StatisticsViewModel.formatChineseDuration(42L))
    assertEquals("59 秒", StatisticsViewModel.formatChineseDuration(59L))
    assertEquals("1 分钟", StatisticsViewModel.formatChineseDuration(60L))
    assertEquals("59 分钟", StatisticsViewModel.formatChineseDuration(3599L))
    assertEquals("1 小时", StatisticsViewModel.formatChineseDuration(3600L))
    assertEquals("1 时 30 分", StatisticsViewModel.formatChineseDuration(5400L))
    assertEquals("42 秒", StatisticsViewModel.formatHourlyDuration(42L))
    assertEquals("2 时 30 分", StatisticsViewModel.formatHourlyDuration(9000L))

    val kpiSec = StatisticsViewModel.formatKpiDuration(42L, compactHoursThreshold = 100L)
    assertEquals("42", kpiSec.primaryValue)
    assertEquals(StatisticsViewState.KpiUnit.SECOND_SHORT, kpiSec.primaryUnit)
    assertNull(kpiSec.secondaryValue)

    val kpiMin = StatisticsViewModel.formatKpiDuration(125L, compactHoursThreshold = 100L)
    assertEquals("2", kpiMin.primaryValue)
    assertEquals(StatisticsViewState.KpiUnit.MINUTE_SHORT, kpiMin.primaryUnit)

    val kpiHourMin = StatisticsViewModel.formatKpiDuration(5400L, compactHoursThreshold = 100L)
    assertEquals("1", kpiHourMin.primaryValue)
    assertEquals(StatisticsViewState.KpiUnit.HOUR_SHORT, kpiHourMin.primaryUnit)
    assertEquals("30", kpiHourMin.secondaryValue)
    assertEquals(StatisticsViewState.KpiUnit.MINUTE_SHORT, kpiHourMin.secondaryUnit)
  }

  @Test
  fun `close navigates back`() {
    viewModel.close()
    verify(exactly = 1) { navigator.goBack() }
  }

  @Test
  fun `clear dialog open and confirm calls repo`() = scope.runTest {
    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.viewState()
    }.test {
      assertFalse(awaitItem().showClearDialog)

      viewModel.onClearClick()
      assertTrue(awaitItem().showClearDialog)

      viewModel.onConfirmClear()
      assertFalse(awaitItem().showClearDialog)

      coVerify(exactly = 1) { statisticRepo.clearStatistics() }
    }
  }
}
