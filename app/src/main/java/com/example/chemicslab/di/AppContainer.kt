package com.example.chemicslab.di

import android.content.Context
import androidx.room.Room
import com.example.chemicslab.BuildConfig
import com.example.chemicslab.data.local.AppDatabase
import com.example.chemicslab.data.remote.ExperimentRemoteDataSource
import com.example.chemicslab.data.remote.supabase.SupabaseExperimentRemoteDataSource
import com.example.chemicslab.data.repository.OfflineFirstExperimentRepository
import com.example.chemicslab.data.repository.RoomAttemptRepository
import com.example.chemicslab.data.sync.SyncWorker
import com.example.chemicslab.domain.repository.AttemptRepository
import com.example.chemicslab.domain.repository.ExperimentRepository
import com.example.chemicslab.domain.simulation.OhmsLawEngine
import com.example.chemicslab.domain.simulation.ReactionRateEngine
import com.example.chemicslab.domain.simulation.TitrationEngine
import com.example.chemicslab.domain.usecase.AddExperimentUseCase
import com.example.chemicslab.domain.usecase.EvaluateExperimentResultUseCase
import com.example.chemicslab.domain.usecase.GetRecommendedExperimentsUseCase
import com.example.chemicslab.domain.usecase.ObserveAttemptUseCase
import com.example.chemicslab.domain.usecase.ObserveAttemptsUseCase
import com.example.chemicslab.domain.usecase.ObserveExperimentUseCase
import com.example.chemicslab.domain.usecase.ObserveExperimentsUseCase
import com.example.chemicslab.domain.usecase.PerformLabActionUseCase
import com.example.chemicslab.domain.usecase.SaveExperimentProgressUseCase
import com.example.chemicslab.domain.usecase.SetFavoriteUseCase
import com.example.chemicslab.domain.usecase.StartExperimentUseCase
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.serializer.KotlinXSerializer
import kotlinx.serialization.json.Json

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true }

    private val database: AppDatabase by lazy {
        Room.databaseBuilder(appContext, AppDatabase::class.java, "chemicslab.db")
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()
    }

    private fun createRemoteDataSource(): ExperimentRemoteDataSource =
        SupabaseExperimentRemoteDataSource(
            createSupabaseClient(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseKey = BuildConfig.SUPABASE_ANON_KEY,
            ) {
                defaultSerializer = KotlinXSerializer(json)
                install(Postgrest)
            }
        )

    val offlineFirstExperimentRepository: OfflineFirstExperimentRepository by lazy {
        OfflineFirstExperimentRepository(
            dao = database.experimentDao(),
            remote = createRemoteDataSource(),
            scheduleSync = { SyncWorker.enqueue(appContext) },
        )
    }

    private val experimentRepository: ExperimentRepository
        get() = offlineFirstExperimentRepository

    private val attemptRepository: AttemptRepository by lazy {
        RoomAttemptRepository(database.attemptDao())
    }

    val titrationEngine: TitrationEngine by lazy { TitrationEngine() }
    val ohmsLawEngine: OhmsLawEngine by lazy { OhmsLawEngine() }
    val reactionRateEngine: ReactionRateEngine by lazy { ReactionRateEngine() }

    val startExperiment by lazy { StartExperimentUseCase() }
    val performLabAction by lazy { PerformLabActionUseCase() }
    val evaluateExperimentResult by lazy { EvaluateExperimentResultUseCase() }
    val saveExperimentProgress by lazy { SaveExperimentProgressUseCase(attemptRepository) }
    val observeAttempts by lazy { ObserveAttemptsUseCase(attemptRepository) }
    val observeAttempt by lazy { ObserveAttemptUseCase(attemptRepository) }

    val observeExperiments by lazy { ObserveExperimentsUseCase(experimentRepository) }
    val observeExperiment by lazy { ObserveExperimentUseCase(experimentRepository) }
    val setFavorite by lazy { SetFavoriteUseCase(experimentRepository) }
    val addExperiment by lazy { AddExperimentUseCase(experimentRepository) }
    val getRecommendedExperiments by lazy { GetRecommendedExperimentsUseCase(experimentRepository) }
}
