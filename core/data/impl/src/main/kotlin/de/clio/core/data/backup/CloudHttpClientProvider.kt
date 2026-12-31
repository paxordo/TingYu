package de.clio.core.data.backup

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@SingleIn(AppScope::class)
public class CloudHttpClientProvider internal constructor(
  public val client: OkHttpClient,
) {
  @Inject
  public constructor() : this(
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .build(),
  )
}
