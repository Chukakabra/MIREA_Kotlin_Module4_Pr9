package com.example.module4_9


import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.util.*

data class WeatherData(
    val city: String,
    val temperature: Int,
    val condition: String
)

class CityWeatherWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    companion object {
        const val PROGRESS = "PROGRESS"
        const val CITY = "CITY"
        const val TEMP = "TEMP"
    }

    override suspend fun doWork(): Result {
        return withContext(Dispatchers.IO) {
            try {
                val city = inputData.getString("city") ?: "Unknown"
                val index = inputData.getInt("index", 0)

                val delayTime = when (city) {
                    "Москва" -> 3000L
                    "Лондон" -> 4000L
                    "Нью-Йорк" -> 5000L
                    "Токио" -> 3500L
                    else -> 3000L
                }

                for (i in 1..10) {
                    delay(delayTime / 10)
                    setProgress(workDataOf(
                        PROGRESS to i * 10,
                        "city" to city,
                        "status" to "Загружаем $city..."
                    ))
                }

                val temp = (0..30).random()

                val outputData = workDataOf(
                    "city" to city,
                    "temperature" to temp,
                    "index" to index
                )

                Result.success(outputData)
            } catch (e: Exception) {
                val errorMessage = e.message ?: "Unknown error"
                Result.failure(workDataOf(
                    "error" to errorMessage
                ))
            }
        }
    }
}

class ReportWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return withContext(Dispatchers.IO) {
            try {
                setProgress(workDataOf(
                    "status" to "Все данные получены, формируем отчёт..."
                ))

                delay(2000)

                val cities = listOf("Москва", "Лондон", "Нью-Йорк", "Токио")
                val temps = cities.map { (0..30).random() }
                val avgTemp = temps.average().toInt()

                val outputData = workDataOf(
                    "report" to "Отчёт готов! Средняя температура +$avgTemp°C",
                    "cities" to cities.joinToString(),
                    "temps" to temps.joinToString(),
                    "avgTemp" to avgTemp
                )

                Result.success(outputData)
            } catch (e: Exception) {
                val errorMessage = e.message ?: "Unknown error"
                Result.failure(workDataOf(
                    "error" to errorMessage
                ))
            }
        }
    }
}