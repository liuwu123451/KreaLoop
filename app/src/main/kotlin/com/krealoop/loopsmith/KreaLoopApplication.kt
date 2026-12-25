package com.krealoop.loopsmith

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.krealoop.loopsmith.attribution.AttributionBootstrap
import com.krealoop.loopsmith.data.network.ApiConfig
import com.krealoop.loopsmith.data.network.ApiConsole
import com.krealoop.loopsmith.data.network.ApiService
import com.krealoop.loopsmith.data.network.ApiSession
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.database.StandaloneDatabaseProvider
import java.io.File
import com.krealoop.loopsmith.data.cache.HomeCache
import com.krealoop.loopsmith.data.network.NetworkClient
import com.krealoop.loopsmith.data.network.RequestBodies
import com.krealoop.loopsmith.data.network.RequestHeaderFactory
import com.krealoop.loopsmith.data.repository.AccountRepository
import com.krealoop.loopsmith.data.repository.BillingRepository
import com.krealoop.loopsmith.data.repository.ComplaintRepository
import com.krealoop.loopsmith.data.repository.GenerationRepository
import com.krealoop.loopsmith.data.repository.NoticeRepository
import com.krealoop.loopsmith.data.repository.TutorialRepository
import com.krealoop.loopsmith.data.repository.WorkRepository
import com.krealoop.loopsmith.data.repository.HomeRepository
import com.krealoop.loopsmith.data.repository.ConfigRepository
import com.krealoop.loopsmith.image.createImageLoader
import com.krealoop.loopsmith.telemetry.EventJournal
import okhttp3.OkHttpClient

/**
 * Application entrance.
 *
 * - Build [AppContainer] (equivalent to lightweight DI, without introducing Hilt/Koin)
 * - Start attribution (SDK or simulation interface), subsequent startup links continue in [com.krealoop.loopsmith.ui.AppViewModel]
 * - Provide global ImageLoader to Coil
 */
class KreaLoopApplication : Application(), SingletonImageLoader.Factory {

    val container: AppContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AppContainer(this)
    }

    override fun onCreate() {
        super.onCreate()
        // Start attribution as early as possible: guest account / login need ad-platform-param.
        // The cold-start "a" event is reported from the splash, using the same cache check.
        container.attributionBootstrap.start()
        registerActivityLifecycleCallbacks(backgroundCallbacks())
    }

    private fun backgroundCallbacks() = object : Application.ActivityLifecycleCallbacks {
        private var started = 0

        override fun onActivityStarted(activity: Activity) {
            started += 1
        }

        override fun onActivityStopped(activity: Activity) {
            started -= 1
            if (started == 0 && !activity.isChangingConfigurations) {
                container.eventJournal.add("ba")
            }
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = container.imageLoader
}

/**
 * Dependency containers: network, warehouse, attribution, images, playback data sources.
 */
class AppContainer(
    context: Application,
) {
    val session = ApiSession(context)
    val headerFactory = RequestHeaderFactory(context, session)
    val requestBodies = RequestBodies(session)

    /** Connection pool/timeout/public client for UA. */
    val baseClient: OkHttpClient = NetworkClient.createBaseClient()

    /** Interface client: obfuscated header + log. */
    val apiClient: OkHttpClient = NetworkClient.createApiClient(baseClient, headerFactory)

    /** Playback client: Do not log the body to prevent the entire video from being stored in the memory first. */
    val playbackClient: OkHttpClient = NetworkClient.createPlaybackClient(baseClient)

    val apiService: ApiService = NetworkClient.createApiService(apiClient)
    val eventJournal = EventJournal(context, apiService, requestBodies)

    val accountRepository = AccountRepository(apiService, session, requestBodies, eventJournal)
    val homeCache = HomeCache(context)
    val homeRepository = HomeRepository(apiService)
    val configRepository = ConfigRepository(apiService, requestBodies, eventJournal)
    val billingRepository = BillingRepository(apiService)
    val complaintRepository = ComplaintRepository(apiService, baseClient)
    val noticeRepository = NoticeRepository(apiService)
    val generationRepository = GenerationRepository(context, apiService, baseClient)
    val workRepository = WorkRepository(apiService)
    val tutorialRepository = TutorialRepository(apiService)

    val attributionBootstrap = AttributionBootstrap(
        context,
        apiService,
        session,
        requestBodies,
        eventJournal,
    )

    val apiConsole = ApiConsole(apiClient, headerFactory)

    val imageLoader: ImageLoader = createImageLoader(context, baseClient)

    /** ExoPlayer's data source: http(s) uses OkHttp, and local/file/content is given to DefaultDataSource. */
    val mediaDataSourceFactory: DataSource.Factory = DefaultDataSource.Factory(
        context,
        OkHttpDataSource.Factory(playbackClient),
    )

    /** Persistent media cache so opening the same template video again does not re-download it. */
    val mediaCache: SimpleCache by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        SimpleCache(
            File(context.cacheDir, "krea_media_cache"),
            LeastRecentlyUsedCacheEvictor(512L * 1024L * 1024L),
            StandaloneDatabaseProvider(context),
        )
    }

    val mediaCacheDataSourceFactory: DataSource.Factory by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        CacheDataSource.Factory()
            .setCache(mediaCache)
            .setUpstreamDataSourceFactory(mediaDataSourceFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    val baseUrl: String get() = ApiConfig.BASE_URL
}