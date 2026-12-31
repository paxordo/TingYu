package de.clio.core.data.repo.internals.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import de.clio.core.data.HourlyListeningStatistic
import de.clio.core.data.HourlyStatistic
import kotlinx.coroutines.flow.Flow

@Dao
public interface HourlyListeningStatisticDao {

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  public suspend fun insert(statistic: HourlyListeningStatistic)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  public suspend fun insertAll(statistics: List<HourlyListeningStatistic>)

  @Query("SELECT * FROM listening_statistics_hourly WHERE date = :date AND hour = :hour LIMIT 1")
  public suspend fun findByDateAndHour(
    date: String,
    hour: Int,
  ): HourlyListeningStatistic?

  @Query("UPDATE listening_statistics_hourly SET durationSeconds = durationSeconds + :additionalSeconds WHERE id = :id")
  public suspend fun addDuration(
    id: Long,
    additionalSeconds: Long,
  )

  @Query("UPDATE listening_statistics_hourly SET durationSeconds = :durationSeconds WHERE id = :id")
  public suspend fun updateDuration(
    id: Long,
    durationSeconds: Long,
  )

  @Query("SELECT hour, SUM(durationSeconds) as totalSeconds FROM listening_statistics_hourly GROUP BY hour ORDER BY hour ASC")
  public fun getAllHourlyStatisticsFlow(): Flow<List<HourlyStatistic>>

  @Query(
    "SELECT hour, SUM(durationSeconds) as totalSeconds FROM listening_statistics_hourly WHERE date >= :startDate GROUP BY hour ORDER BY hour ASC",
  )
  public fun getHourlyStatisticsSinceFlow(startDate: String): Flow<List<HourlyStatistic>>

  @Query("SELECT * FROM listening_statistics_hourly ORDER BY date ASC, hour ASC")
  public suspend fun getAll(): List<HourlyListeningStatistic>

  @Query("SELECT * FROM listening_statistics_hourly ORDER BY date ASC, hour ASC")
  public fun getAllFlow(): Flow<List<HourlyListeningStatistic>>

  @Query("DELETE FROM listening_statistics_hourly")
  public suspend fun clearAll()
}
