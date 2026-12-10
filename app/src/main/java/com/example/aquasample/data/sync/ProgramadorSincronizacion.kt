package com.example.aquasample.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Programa un único trabajo de sincronización que espera a que haya internet.
 *
 * Se usa APPEND_OR_REPLACE para no perder un guardado nuevo mientras el Worker
 * anterior todavía está corriendo, y para no duplicar la cola de sincronización.
 */
object ProgramadorSincronizacion {

    private const val TRABAJO = "sincronizacion-pendientes"

    fun programar(contexto: Context) {
        val restricciones = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val solicitud = OneTimeWorkRequestBuilder<SincronizacionWorker>()
            .setConstraints(restricciones)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30,
                TimeUnit.SECONDS
            )
            .build()

        WorkManager.getInstance(contexto).enqueueUniqueWork(
            TRABAJO,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            solicitud
        )
    }
}