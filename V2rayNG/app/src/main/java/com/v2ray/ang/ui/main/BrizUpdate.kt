package com.v2ray.ang.ui.main

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.CheckUpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/**
 * Бриз: самообновление APK с нашего сайта — панель снизу «Доступно обновление», загрузка с процентами,
 * затем системное окно установки. Только в APK для сайта: в версии для Google Play обновляет магазин
 * (там проверка обновлений выключена — BuildConfig.PLAY_BUILD), а разрешение на установку есть
 * только в манифесте src/site (build.gradle.kts).
 */
object BrizApkUpdater {
    private const val APK_MIME = "application/vnd.android.package-archive"

    private fun dir(activity: Activity) = File(activity.cacheDir, "update").apply { mkdirs() }

    /** Скачать APK; onProgress — 0..100 (только при смене процента). null — ошибка; отмена — через корутину. */
    suspend fun download(activity: Activity, result: CheckUpdateResult, onProgress: (Int) -> Unit): File? =
        withContext(Dispatchers.IO) {
            val url = result.downloadUrl ?: return@withContext null
            if (!url.startsWith(AppConfig.BRIZ_SITE + "/")) return@withContext null  // качаем только с нашего сайта
            dir(activity).listFiles()?.forEach { it.delete() }  // старые и недокачанные файлы
            val file = File(dir(activity), "Briz-${result.latestVersion}.apk")
            val part = File(file.path + ".part")
            try {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                }
                try {
                    if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                    val total = conn.contentLengthLong
                    var done = 0L
                    var shown = -1
                    conn.inputStream.use { input ->
                        part.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                coroutineContext.ensureActive()  // «Отмена»
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                done += n
                                val p = if (total > 0) (done * 100 / total).toInt() else 0
                                if (p != shown) {
                                    shown = p
                                    withContext(Dispatchers.Main) { onProgress(p) }
                                }
                            }
                        }
                    }
                    if (total > 0 && done != total) return@withContext null
                } finally {
                    conn.disconnect()
                }
                if (!part.renameTo(file)) return@withContext null
                file
            } catch (e: Exception) {
                part.delete()
                if (e is kotlinx.coroutines.CancellationException) throw e
                null
            }
        }

    /** Можно ли ставить APK прямо сейчас (Android 8+: разрешение «Установка неизвестных приложений» для Бриза). */
    fun canInstall(activity: Activity): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || activity.packageManager.canRequestPackageInstalls()

    /** Открыть настройку «Разрешить установку из этого источника» для Бриза. */
    fun openInstallPermission(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            activity.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:${activity.packageName}"))
            )
        }
    }

    /** Системное окно установки скачанного APK. */
    fun install(activity: Activity, file: File) {
        val uri = FileProvider.getUriForFile(activity, "${BuildConfig.APPLICATION_ID}.cache", file)  // провайдер из основного манифеста (весь cache)
        activity.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, APK_MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/** Состояние панели обновления: предложение, загрузка (проценты) или «скачано — нужна установка». */
sealed interface BrizUpdateStage {
    data object Offer : BrizUpdateStage
    data class Downloading(val percent: Int) : BrizUpdateStage
    data class Ready(val file: File) : BrizUpdateStage
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrizUpdateSheet(
    result: CheckUpdateResult,
    stage: BrizUpdateStage,
    onUpdate: () -> Unit,
    onInstall: () -> Unit,
    onLater: () -> Unit,
    onCancel: () -> Unit,
) {
    val downloading = stage is BrizUpdateStage.Downloading
    // лямбда должна быть одной и той же: состояние панели запоминается по ней, новая лямбда — новая (скрытая) панель
    val downloadingNow = rememberUpdatedState(downloading)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = remember { { v: SheetValue -> v != SheetValue.Hidden || !downloadingNow.value } }  // пока качаем — свайпом не закрыть, только «Отмена»
    )
    ModalBottomSheet(
        onDismissRequest = { if (!downloading) onLater() },
        sheetState = sheetState,
        containerColor = BrizCard,
        contentColor = BrizText,
        scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f),
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.briz_update_title),
                    fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = BrizText,
                    modifier = Modifier.weight(1f)
                )
                if (!downloading) {
                    IconButton(onClick = onLater) {
                        Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_briz_close_24dp), contentDescription = stringResource(R.string.briz_update_later), tint = BrizText)
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }
            Column(
                Modifier.padding(end = 8.dp).widthIn(max = 480.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (stage) {
                    is BrizUpdateStage.Downloading -> {
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth()) {
                            Text(
                                stringResource(if (stage.percent >= 100) R.string.briz_update_installing else R.string.briz_update_downloading),
                                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                            )
                            Text("${stage.percent}%", fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(BrizLine)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(stage.percent.coerceIn(0, 100) / 100f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(BrizNeon, BrizBlue)))
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        TextButton(onClick = onCancel, modifier = Modifier.tvFocus(RoundedCornerShape(12.dp))) {
                            Text(stringResource(R.string.briz_update_cancel), color = BrizText, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    else -> {
                        Text(stringResource(R.string.briz_update_available), color = BrizDim, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(result.latestVersion.orEmpty(), fontSize = 36.sp, fontWeight = FontWeight.Bold, color = BrizText)
                        Text(
                            "${BuildConfig.VERSION_NAME}  →  ${result.latestVersion.orEmpty()}",
                            color = BrizOff, fontSize = 13.sp
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            result.releaseNotes?.takeIf { it.isNotBlank() } ?: stringResource(R.string.briz_update_notes_default),
                            color = BrizDim, fontSize = 14.sp, textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))
                        val ready = stage is BrizUpdateStage.Ready
                        Button(
                            onClick = if (ready) onInstall else onUpdate,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrizBlue, contentColor = BrizText),
                            modifier = Modifier.fillMaxWidth().height(52.dp).tvFocus(RoundedCornerShape(16.dp))
                        ) {
                            Text(
                                stringResource(if (ready) R.string.briz_update_install else R.string.briz_update_now),
                                fontSize = 16.sp, fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = onLater, modifier = Modifier.tvFocus(RoundedCornerShape(12.dp))) {
                            Text(stringResource(R.string.briz_update_later), color = BrizText, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
