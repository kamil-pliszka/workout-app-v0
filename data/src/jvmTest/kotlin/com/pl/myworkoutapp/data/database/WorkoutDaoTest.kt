package com.pl.myworkoutapp.data.database

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.pl.myworkoutapp.data.mappers.WorkoutEntityTreeBuilder
import com.pl.myworkoutapp.data.mappers.WorkoutFlatteningMapper
import com.pl.myworkoutapp.data.repository.WorkoutRepositoryImpl
import com.pl.myworkoutapp.domain.model.Difficulty
import com.pl.myworkoutapp.domain.model.exercise.BuiltInExerciseId
import com.pl.myworkoutapp.domain.model.exercise.Quantity
import com.pl.myworkoutapp.domain.model.exercise.QuantityType
import com.pl.myworkoutapp.domain.model.exercise.asExerciseId
import com.pl.myworkoutapp.domain.model.workout.WorkoutExercise
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Instant

class WorkoutDaoTest {

    @Test
    fun insertWorkout_rollsBackWorkoutAndItemsWhenNestedItemHasInvalidParent() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder<WorkoutDatabase>()
            .setDriver(BundledSQLiteDriver())
            .build()
        val workout = CustomWorkoutEntity(
            id = 0,
            name = "Atomic workout",
            description = "test",
            imageUri = null,
            basedOn = null,
            difficulty = Difficulty.BEGINNER.name,
            estimatedDuration = 60,
            baseKcalPerKg = 1.0,
        )
        val validFlatItems = WorkoutFlatteningMapper().flatten(
            listOf(
                WorkoutExercise(
                    BuiltInExerciseId.PUSH_UP.asExerciseId(),
                    Quantity(QuantityType.REPS, 5),
                ),
            ),
        )
        val invalidFlatItems = validFlatItems + validFlatItems.single().copy(
            parentIndex = 4,
            position = 0,
        )

        try {
            assertFailsWith<IllegalArgumentException> {
                database.workoutDao.insertWorkout(workout, invalidFlatItems)
            }

            assertNull(database.workoutDao.getWorkoutById(1L))
            assertEquals(emptyList(), database.workoutDao.getSortedItemsByWorkoutId(1L))
        } finally {
            database.close()
        }
    }

    @Test
    fun clearAllData_removesWorkoutTreeSessionsAndCustomExercises() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder<WorkoutDatabase>()
            .setDriver(BundledSQLiteDriver())
            .build()
        val workout = CustomWorkoutEntity(
            id = 0,
            name = "Workout to remove",
            description = "test",
            imageUri = null,
            basedOn = null,
            difficulty = Difficulty.BEGINNER.name,
            estimatedDuration = 60,
            baseKcalPerKg = 1.0,
        )
        val flatItems = WorkoutFlatteningMapper().flatten(
            listOf(
                WorkoutExercise(
                    BuiltInExerciseId.PUSH_UP.asExerciseId(),
                    Quantity(QuantityType.REPS, 5),
                ),
            ),
        )

        try {
            database.workoutDao.insertWorkout(workout, flatItems)
            val sessionId = database.workoutDao.insertSession(
                WorkoutSessionEntity(
                    id = 0,
                    planId = null,
                    workoutId = "builtin:push-up",
                    startTime = Instant.fromEpochMilliseconds(0),
                    endTime = null,
                    progress = 0f,
                    estimatedDuration = 60,
                    estimatedCalories = 10,
                    executionTime = 0.0,
                    calories = 0.0,
                    currentStepIndex = 0,
                ),
            )
            database.exerciseDao.insert(
                CustomExerciseEntity(
                    id = 0,
                    name = "Custom exercise",
                    description = null,
                    imageUri = "/files/custom.jpg",
                    basedOn = null,
                    muscle = "LEGS",
                    exerciseType = "STRENGTH",
                    equipment = "NONE",
                    met = 5.0,
                    quantityType = QuantityType.REPS.name,
                    defaultQuantityVal = 10,
                    secondsPerRep = null,
                    metersPerSecond = null,
                ),
            )

            WorkoutRepositoryImpl(
                workoutDao = database.workoutDao,
                exerciseDao = database.exerciseDao,
                flatteningMapper = WorkoutFlatteningMapper(),
                workoutTreeBuilder = WorkoutEntityTreeBuilder(),
            ).clearAllData()

            assertNull(database.workoutDao.getWorkoutById(1L))
            assertEquals(emptyList(), database.workoutDao.getSortedItemsByWorkoutId(1L))
            assertNull(database.workoutDao.getWorkoutSessionById(sessionId))
            assertEquals(emptyList(), database.exerciseDao.getAllExercises())
        } finally {
            database.close()
        }
    }
}
