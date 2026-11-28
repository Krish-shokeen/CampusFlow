package com.example.campusflow.viewmodel

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.campusflow.CampusFlowApplication

/**
 * Provides Factory to create instances of ViewModels for the entire app.
 * This replaces Hilt/Dagger by manually injecting dependencies from the AppContainer.
 */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer {
            val container = campusFlowApplication().container
            AuthViewModel(
                container.authRepository,
                container.userRepository,
                container.universityRepository
            )
        }
        initializer {
            TaskViewModel(campusFlowApplication().container.taskRepository)
        }
        initializer {
            AssignmentViewModel(
                campusFlowApplication().container.assignmentRepository,
                campusFlowApplication().container.subjectRepository
            )
        }
        initializer {
            AttendanceViewModel(
                campusFlowApplication().container.attendanceRepository,
                campusFlowApplication().container.subjectRepository
            )
        }
        initializer {
            QuizViewModel(campusFlowApplication().container.quizRepository)
        }
        initializer {
            NoteViewModel(campusFlowApplication().container.noteRepository)
        }
        initializer {
            StudyPlannerViewModel(
                campusFlowApplication().container.studyPlannerRepository,
                campusFlowApplication().container.subjectRepository
            )
        }
        initializer {
            val container = campusFlowApplication().container
            ProfileViewModel(container.userRepository, container.universityRepository)
        }
        initializer {
            StatisticsViewModel(campusFlowApplication().container.statisticsRepository)
        }
        initializer {
            ErpViewModel(campusFlowApplication().container.erpRepository)
        }
        initializer {
            val container = campusFlowApplication().container
            ErpSyncViewModel(container.erpRepository, container.erpSyncRepository)
        }
        initializer {
            UniversityStudentViewModel(campusFlowApplication().container.universityAcademicRepository)
        }
        initializer {
            TeacherAcademicViewModel(campusFlowApplication().container.universityAcademicRepository)
        }
    }
}

/**
 * Extension function to quickly get the application instance from CreationExtras.
 */
fun CreationExtras.campusFlowApplication(): CampusFlowApplication =
    (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CampusFlowApplication)
