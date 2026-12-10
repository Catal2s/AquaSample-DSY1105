package com.example.aquasample.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.aquasample.data.MuestraRepository

/**
 * Reintenta subir al backend las muestras pendientes cuando WorkManager lo decide.
 * 'sincronizarPendientes()' devuelve true si ya no queda nada por reintentar.
 * Si no hay conexión o el servidor falla, devuelve false y WorkManager reintenta más tarde con la política que se configure al programarlo.
 * */

class SincronizacionWorker(
    contexto: Context,
    parametros: WorkerParameters
) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        MuestraRepository.inicializar(applicationContext)

        return if (MuestraRepository.instancia.sincronizarPendientes()) {
            Result.success()
        } else {
            Result.retry()
        }
    }
}
