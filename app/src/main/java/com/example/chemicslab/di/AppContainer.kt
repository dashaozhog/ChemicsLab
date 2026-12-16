package com.example.chemicslab.di

import android.content.Context
import androidx.room.Room
import com.example.chemicslab.BuildConfig
import com.example.chemicslab.data.local.AppDatabase
import com.example.chemicslab.data.remote.ClassAndUserRemoteDataSource
import com.example.chemicslab.data.remote.ExperimentRemoteDataSource
import com.example.chemicslab.data.remote.supabase.SupabaseClassAndUserRemoteDataSource
import com.example.chemicslab.data.remote.supabase.SupabaseExperimentRemoteDataSource
import com.example.chemicslab.data.repository.OfflineFirstExperimentRepository
import com.example.chemicslab.data.repository.RoomAttemptRepository
import com.example.chemicslab.data.repository.RoomClassRepository
import com.example.chemicslab.data.repository.RoomUserRepository
import com.example.chemicslab.data.sync.SyncWorker
import com.example.chemicslab.domain.repository.AttemptRepository
import com.example.chemicslab.domain.repository.ClassRepository
import com.example.chemicslab.domain.repository.ExperimentRepository
import com.example.chemicslab.domain.repository.UserRepository
import com.example.chemicslab.domain.simulation.BallisticsEngine
import com.example.chemicslab.domain.simulation.DensityExperimentEngine
import com.example.chemicslab.domain.simulation.InclinedPlaneEngine
import com.example.chemicslab.domain.simulation.MissileInterceptEngine
import com.example.chemicslab.domain.simulation.OhmsLawEngine
import com.example.chemicslab.domain.simulation.ReactionRateEngine
import com.example.chemicslab.domain.simulation.StatesOfMatterEngine
import com.example.chemicslab.domain.simulation.TitrationEngine
import com.example.chemicslab.domain.usecase.AddExperimentUseCase
import com.example.chemicslab.domain.usecase.AssignClassTaskUseCase
import com.example.chemicslab.domain.usecase.CompleteClassTaskUseCase
import com.example.chemicslab.domain.usecase.CreateClassUseCase
import com.example.chemicslab.domain.usecase.DeleteExperimentUseCase
import com.example.chemicslab.domain.usecase.EvaluateExperimentResultUseCase
import com.example.chemicslab.domain.usecase.GetRecommendedExperimentsUseCase
import com.example.chemicslab.domain.usecase.JoinClassByCodeUseCase
import com.example.chemicslab.domain.usecase.LoginUserUseCase
import com.example.chemicslab.domain.usecase.LogoutUserUseCase
import com.example.chemicslab.domain.usecase.ObserveAttemptUseCase
import com.example.chemicslab.domain.usecase.ObserveAttemptsUseCase
import com.example.chemicslab.domain.usecase.ObserveCurrentUserUseCase
import com.example.chemicslab.domain.usecase.ObserveExperimentUseCase
import com.example.chemicslab.domain.usecase.ObserveExperimentsUseCase
import com.example.chemicslab.domain.usecase.ObserveJournalWorkspaceUseCase
import com.example.chemicslab.domain.usecase.PerformLabActionUseCase
import com.example.chemicslab.domain.usecase.RegisterUserUseCase
import com.example.chemicslab.domain.usecase.SaveExperimentProgressUseCase
import com.example.chemicslab.domain.usecase.SetFavoriteUseCase
import com.example.chemicslab.domain.usecase.StartExperimentUseCase
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.serializer.KotlinXSerializer
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true }

    private val database: AppDatabase by lazy {
        Room.databaseBuilder(appContext, AppDatabase::class.java, "chemicslab.db")
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
            )
            .build()
    }

    private val supabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_ANON_KEY,
        ) {
            defaultSerializer = KotlinXSerializer(json)
            install(Postgrest)
        }
    }

    private fun createRemoteDataSource(): ExperimentRemoteDataSource =
        SupabaseExperimentRemoteDataSource(supabaseClient)

    private val classAndUserRemoteDataSource: ClassAndUserRemoteDataSource by lazy {
        SupabaseClassAndUserRemoteDataSource(supabaseClient)
    }

    private val userRepository: UserRepository by lazy {
        RoomUserRepository(
            context = appContext,
            userDao = database.userDao(),
            remote = classAndUserRemoteDataSource,
        )
    }

    private val currentUserIdFlow by lazy {
        userRepository.observeCurrentUser().map { it?.id }
    }

    val offlineFirstExperimentRepository: OfflineFirstExperimentRepository by lazy {
        OfflineFirstExperimentRepository(
            dao = database.experimentDao(),
            remote = createRemoteDataSource(),
            scheduleSync = { SyncWorker.enqueue(appContext) },
            observeCurrentUserId = currentUserIdFlow,
            getCurrentUserId = { userRepository.getCurrentUser()?.id },
            favoriteDao = database.userFavoriteDao(),
        )
    }

    private val experimentRepository: ExperimentRepository
        get() = offlineFirstExperimentRepository

    private val attemptRepository: AttemptRepository by lazy {
        RoomAttemptRepository(
            attemptDao = database.attemptDao(),
            observeCurrentUserId = currentUserIdFlow,
            getCurrentUserId = { userRepository.getCurrentUser()?.id },
        )
    }

    private val classRepository: ClassRepository by lazy {
        RoomClassRepository(
            classDao = database.classDao(),
            userDao = database.userDao(),
            remote = classAndUserRemoteDataSource,
        )
    }

    val titrationEngine: TitrationEngine by lazy { TitrationEngine() }
    val ohmsLawEngine: OhmsLawEngine by lazy { OhmsLawEngine() }
    val reactionRateEngine: ReactionRateEngine by lazy { ReactionRateEngine() }
    val densityEngine: DensityExperimentEngine by lazy { DensityExperimentEngine() }
    val statesOfMatterEngine: StatesOfMatterEngine by lazy { StatesOfMatterEngine() }
    val ballisticsEngine: BallisticsEngine by lazy { BallisticsEngine() }
    val missileInterceptEngine: MissileInterceptEngine by lazy { MissileInterceptEngine() }
    val inclinedPlaneEngine: InclinedPlaneEngine by lazy { InclinedPlaneEngine() }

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
    val deleteExperiment by lazy { DeleteExperimentUseCase(experimentRepository) }
    val getRecommendedExperiments by lazy { GetRecommendedExperimentsUseCase(experimentRepository) }

    val registerUser by lazy { RegisterUserUseCase(userRepository) }
    val loginUser by lazy { LoginUserUseCase(userRepository) }
    val logoutUser by lazy { LogoutUserUseCase(userRepository) }
    val observeCurrentUser by lazy { ObserveCurrentUserUseCase(userRepository) }
    val createClass by lazy { CreateClassUseCase(classRepository) }
    val joinClassByCode by lazy { JoinClassByCodeUseCase(classRepository) }
    val assignClassTask by lazy { AssignClassTaskUseCase(classRepository) }
    val completeClassTask by lazy { CompleteClassTaskUseCase(userRepository, classRepository) }
    val observeJournalWorkspace by lazy { ObserveJournalWorkspaceUseCase(classRepository) }
}
