package com.example.module4_9

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.work.*
import com.example.module4_9.WeatherApp.Companion.CHANNEL_ID
import com.example.module4_9.WeatherApp.Companion.NOTIFICATION_ID
import java.util.*

class MainActivity : ComponentActivity() {

    private val workManager = WorkManager.getInstance(this)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            MaterialTheme {
                WeatherScreen(workManager, LocalLifecycleOwner.current)
            }
        }
    }
}

@Composable
fun WeatherScreen(
    workManager: WorkManager,
    lifecycleOwner: LifecycleOwner
) {
    val context = LocalContext.current
    var isCollecting by remember { mutableStateOf(false) }
    var currentStatus by remember { mutableStateOf("") }
    var resultText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf("") }

    val cities = listOf("Москва", "Лондон", "Нью-Йорк", "Токио")
    val completedCities = remember { mutableStateListOf<String>() }

    LaunchedEffect(isCollecting) {
        if (isCollecting) {
            workManager.getWorkInfosForUniqueWorkLiveData("weather_collection")
                .observe(lifecycleOwner) { workInfos ->
                    workInfos?.let { infos ->
                        completedCities.clear()
                        infos.forEach { info ->
                            if (info.state == WorkInfo.State.SUCCEEDED) {
                                info.outputData.getString("city")?.let { city ->
                                    completedCities.add(city)
                                }
                            }
                        }

                        val reportInfo = infos.find { it.tags.contains("report") }

                        if (reportInfo != null) {
                            when (reportInfo.state) {
                                WorkInfo.State.SUCCEEDED -> {
                                    isCollecting = false
                                    resultText = reportInfo.outputData.getString("report")
                                        ?: "Готово!"
                                    errorText = ""
                                }
                                WorkInfo.State.FAILED -> {
                                    isCollecting = false
                                    errorText = reportInfo.outputData.getString("error")
                                        ?: "Ошибка"
                                    resultText = ""
                                }
                                else -> {
                                    currentStatus = when {
                                        completedCities.isEmpty() ->
                                            "Загружаем погоду для ${cities.size} городов..."
                                        completedCities.size < cities.size -> {
                                            val remaining = cities.size - completedCities.size
                                            "Готово: ${completedCities.joinToString()} и ещё $remaining в процессе..."
                                        }
                                        else -> "Все данные получены, формируем отчёт..."
                                    }
                                }
                            }
                        }
                    }
                }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Прогноз погоды",
            fontSize = 28.sp,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isCollecting) {
                    Text(
                        text = currentStatus,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )

                    Text(
                        text = "Города: ${completedCities.size}/${cities.size}",
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                } else if (resultText.isNotEmpty()) {
                    Text(
                        text = "✅ Готово!",
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Text(
                        text = resultText,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                } else if (errorText.isNotEmpty()) {
                    Text(
                        text = "❌ Ошибка",
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Text(
                        text = errorText,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(8.dp)
                    )
                } else {
                    Text(
                        text = "Нажмите кнопку для сбора прогноза",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                isCollecting = true
                resultText = ""
                errorText = ""
                completedCities.clear()
                startWeatherCollection(context, workManager, cities)
            },
            enabled = !isCollecting,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text(
                text = if (isCollecting) "Сбор данных..." else "Собрать прогноз",
                fontSize = 18.sp
            )
        }
    }
}

private fun startWeatherCollection(
    context: Context,
    workManager: WorkManager,
    cities: List<String>
) {
    val cityWorkers = cities.mapIndexed { index, city ->
        OneTimeWorkRequestBuilder<CityWeatherWorker>()
            .setInputData(
                workDataOf(
                    "city" to city,
                    "index" to index
                )
            )
            .addTag("city_$index")
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
    }

    val reportWorker = OneTimeWorkRequestBuilder<ReportWorker>()
        .addTag("report")
        .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        .build()

    workManager
        .beginUniqueWork(
            "weather_collection",
            ExistingWorkPolicy.REPLACE,
            cityWorkers
        )
        .then(reportWorker)
        .enqueue()

    showWeatherNotification(context, "Начинаем сбор данных о погоде...")
}

@SuppressLint("MissingPermission")
private fun showWeatherNotification(context: Context, message: String) {
    val notificationManager = androidx.core.app.NotificationManagerCompat.from(context)

    val notification = androidx.core.app.NotificationCompat.Builder(context, CHANNEL_ID)
        .setContentTitle("Прогноз погоды")
        .setContentText(message)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setOngoing(true)
        .build()

    notificationManager.notify(NOTIFICATION_ID, notification)
}