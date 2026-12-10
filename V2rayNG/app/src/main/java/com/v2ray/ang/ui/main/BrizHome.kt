package com.v2ray.ang.ui.main

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Бриз: минималистичный главный экран, как в приложении для компьютера (макет site/apps.html):
 * карточка сервера → большое облачко-кнопка (выключено / подключаем / включено) → состояние и таймер →
 * быстрый выбор сервера флажками → полоска подписки с «Продлить». Полный список профилей v2rayNG — в меню.
 */
private enum class PowerState { Off, Connecting, On }

/** Флаг-эмодзи в начале названия сервера («🇳🇱 Нидерланды») и название без него. */
private fun splitFlag(name: String): Pair<String?, String> {
    val cps = name.trim().codePoints().toArray()
    fun regional(cp: Int) = cp in 0x1F1E6..0x1F1FF
    if (cps.size >= 2 && regional(cps[0]) && regional(cps[1])) {
        val flag = String(cps, 0, 2)
        val rest = String(cps, 2, cps.size - 2).trim().trimStart('-', '—', '|', '·', ' ')
        return flag to rest.ifBlank { name.trim() }
    }
    return null to name.trim()
}

private fun Modifier.brizCard(shape: Shape): Modifier = this
    .clip(shape)
    .background(BrizCard)
    .border(BorderStroke(1.dp, BrizLine), shape)

@Composable
fun BrizHome(
    contentPadding: PaddingValues,
    mainViewModel: MainViewModel,
    groups: List<GroupMapItem>,
    selectedGuid: String?,
    isRunning: Boolean,
    statusText: String,
    onAction: (MainAction) -> Unit,
) {
    // подписка Бриза — группа с данными подписки; пока она не скачалась — любая, кроме служебной «Default»
    val group = groups.firstOrNull { it.usageInfo != null }
        ?: groups.firstOrNull { it.id != AppConfig.DEFAULT_SUBSCRIPTION_ID }
        ?: groups.first()
    val servers = mainViewModel.serverGroupState(group.id).collectAsStateWithLifecycle().value.servers
    val list = servers.map { it.guid to it.profile.remarks }
    val current = servers.firstOrNull { it.guid == selectedGuid }
    var showPicker by remember { mutableStateOf(false) }
    val tv = rememberIsTv()
    val powerFocus = remember { FocusRequester() }

    // «Подключаем» — от нажатия до запуска службы (не дольше 20 секунд)
    var pending by remember { mutableStateOf(false) }
    LaunchedEffect(isRunning) { pending = false }
    LaunchedEffect(pending) { if (pending) { delay(20_000); pending = false } }
    val state = when {
        isRunning -> PowerState.On
        pending -> PowerState.Connecting
        else -> PowerState.Off
    }
    val toggle = {
        if (!isRunning) pending = true
        onAction(MainAction.ToggleService)
    }

    val card: @Composable () -> Unit = {
        ServerCard(name = current?.profile?.remarks, onClick = { showPicker = true })
    }
    val power: @Composable (Modifier) -> Unit = { m -> PowerCloud(state, powerFocus, toggle, m) }
    val status: @Composable () -> Unit = {
        Status(state, isRunning, statusText, onTest = { onAction(MainAction.TestCurrentServer) })
    }
    val button: @Composable () -> Unit = { PowerButton(state, toggle) }
    val quick: @Composable () -> Unit = {
        QuickServers(list, selectedGuid, onPick = { onAction(MainAction.SelectServer(it)) }, onAll = { showPicker = true })
    }
    val sub: @Composable () -> Unit = {
        SubscriptionStrip(
            group = group,
            addLabel = stringResource(if (tv) R.string.briz_tv_add else R.string.briz_paste_link),
            onAdd = { onAction(if (tv) MainAction.TvLink else MainAction.ImportClipboard) },
        )
    }

    if (tv) {
        // телевизор: слева сервер, состояние и подписка, справа — большое облачко; фокус сразу на нём
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(BrizNight)
                .padding(contentPadding)
                .padding(horizontal = 48.dp, vertical = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(40.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)
            ) { card(); status(); button(); quick(); sub() }
            power(Modifier.weight(1f))
        }
        LaunchedEffect(Unit) { runCatching { powerFocus.requestFocus() } }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BrizNight)
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            card()
            power(Modifier.fillMaxWidth(0.82f))
            status()
            button()
            quick()
            sub()
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    if (showPicker) {
        ServerPicker(
            servers = list,
            selectedGuid = selectedGuid,
            onRefresh = { onAction(MainAction.UpdateGroupSubscription(group.id)) },
            onPick = { guid ->
                showPicker = false
                onAction(MainAction.SelectServer(guid))
            },
            onDismiss = { showPicker = false }
        )
    }
}

/** Значок сервера без страны: «Лучший» — молния, «Запасной» — спасательный круг,
 *  сервер со щитом в названии («Белые списки», VLESS + XHTTP через CDN) — щит, остальные — облачко Бриза. */
private fun badgeFor(name: String?): Int {
    val s = name.orEmpty().lowercase()
    return when {
        "лучш" in s || "best" in s || "auto" in s -> R.drawable.briz_best
        "запас" in s || "резерв" in s || "backup" in s || "reserve" in s -> R.drawable.briz_backup
        // щит в названии (сейчас «Белые списки», раньше «Если интернет ограничен») — VLESS + XHTTP через CDN
        "\uD83D\uDEE1" in s || "ограничен" in s || "белые спис" in s || "limited" in s || "whitelist" in s -> R.drawable.briz_limited
        else -> R.drawable.briz_logo
    }
}

/** Круг с флагом страны; без флага — значок по названию сервера (badgeFor). */
@Composable
private fun FlagBadge(flag: String?, name: String? = null, size: Int = 40, selected: Boolean = false) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(BrizTile)
            .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) BrizNeon else BrizLine), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (flag != null) Text(flag, fontSize = (size * 0.5f).sp)
        else badgeFor(name).let { icon ->
            // щит нарисован на тёмном квадрате — растягиваем на весь круг, углы срезает круг
            Image(painterResource(icon), contentDescription = null,
                contentScale = if (icon == R.drawable.briz_limited) ContentScale.Crop else ContentScale.Fit,
                modifier = if (icon == R.drawable.briz_limited) Modifier.fillMaxSize() else Modifier.fillMaxWidth(0.72f))
        }
    }
}

@Composable
private fun ServerCard(name: String?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val (flag, title) = if (name.isNullOrBlank()) null to stringResource(R.string.briz_server_none) else splitFlag(name)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .tvFocus(shape)
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .brizCard(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        FlagBadge(flag, name)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = BrizText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.briz_server_hint), color = BrizDim, fontSize = 13.sp, maxLines = 1)
        }
        Icon(painterResource(R.drawable.ic_briz_chevron_24dp), contentDescription = null, tint = BrizDim)
    }
}

/** Главная кнопка — само облачко: серое грустное, загорающееся, светящееся с улыбкой. */
@Composable
private fun PowerCloud(state: PowerState, focus: FocusRequester, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(36.dp)
    val desc = stringResource(R.string.briz_power_desc)
    Box(
        modifier = modifier
            .focusRequester(focus)
            .tvFocus(shape)
            .widthIn(max = 420.dp)
            .aspectRatio(1.25f)
            .clip(shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center
    ) {
        Crossfade(targetState = state, animationSpec = tween(450), label = "briz-power") { s ->
            Image(
                painter = painterResource(
                    when (s) {
                        PowerState.Off -> R.drawable.briz_state_off
                        PowerState.Connecting -> R.drawable.briz_state_connecting
                        PowerState.On -> R.drawable.briz_state_on
                    }
                ),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun Status(state: PowerState, isRunning: Boolean, statusText: String, onTest: () -> Unit) {
    // таймер с момента подключения
    var since by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isRunning) {
        since = if (isRunning) System.currentTimeMillis() else 0L
        while (isRunning) { now = System.currentTimeMillis(); delay(1000) }
    }
    val secs = if (since == 0L) 0L else ((now - since) / 1000).coerceAtLeast(0)
    val timer = String.format(Locale.US, "%02d:%02d:%02d", secs / 3600, secs / 60 % 60, secs % 60)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(
                when (state) {
                    PowerState.Off -> R.string.briz_state_off
                    PowerState.Connecting -> R.string.briz_state_connecting
                    PowerState.On -> R.string.briz_state_on
                }
            ),
            color = if (state == PowerState.On) BrizNeon else BrizText,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        Text(timer, color = BrizDim, fontSize = 17.sp, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(
                when (state) {
                    PowerState.Off -> R.string.briz_hint_off
                    PowerState.Connecting -> R.string.briz_hint_connecting
                    PowerState.On -> R.string.briz_hint_on
                }
            ),
            color = BrizDim,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        // результат проверки задержки v2rayNG; по нажатию — проверить ещё раз
        if (isRunning && statusText.isNotBlank()) {
            Text(
                statusText,
                color = BrizDim,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onTest).padding(6.dp)
            )
        }
    }
}

/** Большая кнопка «Подключить / Отключить» под облачком — чтобы было понятно, что нажимать (облачко тоже нажимается). */
@Composable
private fun PowerButton(state: PowerState, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val on = state == PowerState.On
    Button(
        onClick = onClick,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = when (state) {
                PowerState.Off -> BrizBlue
                PowerState.Connecting -> BrizBlue.copy(alpha = 0.55f)
                PowerState.On -> BrizTile
            },
            contentColor = BrizText
        ),
        border = if (on) BorderStroke(1.dp, BrizLine) else null,
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().height(76.dp).tvFocus(shape)
    ) {
        Text(
            stringResource(
                when (state) {
                    PowerState.Off -> R.string.briz_connect
                    PowerState.Connecting -> R.string.briz_state_connecting
                    PowerState.On -> R.string.briz_disconnect
                }
            ) + if (state == PowerState.Connecting) "…" else "",
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Быстрый выбор: первые серверы подписки флажками и «все серверы». */
@Composable
private fun QuickServers(
    servers: List<Pair<String, String>>,
    selectedGuid: String?,
    onPick: (String) -> Unit,
    onAll: () -> Unit,
) {
    if (servers.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        servers.take(4).forEach { (guid, name) ->
            val selected = guid == selectedGuid
            Box(
                modifier = Modifier
                    .tvFocus(CircleShape)
                    .clip(CircleShape)
                    .clickable { onPick(guid) }
                    .semantics { contentDescription = name }
            ) { FlagBadge(splitFlag(name).first, name, size = 48, selected = selected) }
        }
        val allDesc = stringResource(R.string.briz_all_servers)
        Box(
            modifier = Modifier
                .tvFocus(CircleShape)
                .size(48.dp)
                .clip(CircleShape)
                .background(BrizTile)
                .border(BorderStroke(1.dp, BrizLine), CircleShape)
                .clickable(onClick = onAll)
                .semantics { contentDescription = allDesc },
            contentAlignment = Alignment.Center
        ) { Icon(painterResource(R.drawable.ic_briz_grid_24dp), contentDescription = null, tint = BrizDim) }
    }
}

/** Полоска подписки: срок, «Продлить» (бот) и «Вставить ссылку» (новая подписка из буфера). */
@Composable
private fun SubscriptionStrip(group: GroupMapItem, addLabel: String, onAdd: () -> Unit) {
    val context = LocalContext.current
    val info = group.usageInfo
    val now = System.currentTimeMillis() / 1000
    val text = when {
        info == null -> stringResource(R.string.briz_sub_none)
        info.expire == 0L -> stringResource(R.string.briz_sub_forever)
        info.expire < now -> stringResource(R.string.briz_sub_inactive)
        else -> stringResource(
            R.string.briz_sub_until,
            DateFormat.getDateInstance(DateFormat.LONG, Locale.getDefault()).format(Date(info.expire * 1000))
        )
    }
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().brizCard(shape).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(text, color = BrizText, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (info != null && info.total > 0) {
                    Text(
                        "${stringResource(R.string.briz_sub_traffic)}: ${bytes(info.upload + info.download)} / ${bytes(info.total)}",
                        color = BrizDim, fontSize = 12.sp
                    )
                }
            }
            if (!BuildConfig.PLAY_BUILD) Text(  // Бриз: в Google Play без ссылки на продление мимо магазина
                stringResource(R.string.briz_sub_renew),
                color = BrizNeon,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .tvFocus(RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { Utils.openUri(context, "${AppConfig.BRIZ_BOT}?start=renew") }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(top = 6.dp)
                .tvFocus(RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onAdd)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(painterResource(R.drawable.ic_briz_paste_24dp), contentDescription = null, tint = BrizDim,
                modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(addLabel, color = BrizDim, fontSize = 13.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServerPicker(
    servers: List<Pair<String, String>>,
    selectedGuid: String?,
    onRefresh: () -> Unit,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = BrizCard) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 20.dp, end = 8.dp)) {
            Text(
                text = stringResource(R.string.briz_pick_server),
                color = BrizText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRefresh, modifier = Modifier.tvFocus(CircleShape)) {
                Icon(painterResource(R.drawable.ic_refresh_24dp), contentDescription = null, tint = BrizDim)
            }
        }
        val selectedFocus = remember { FocusRequester() }
        LazyColumn(modifier = Modifier.padding(bottom = 24.dp)) {
            items(servers) { (guid, name) ->
                val selected = guid == selectedGuid
                val (flag, title) = splitFlag(name)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .then(if (selected) Modifier.focusRequester(selectedFocus) else Modifier)
                        .tvFocus(RoundedCornerShape(12.dp))
                        .fillMaxWidth()
                        .clickable { onPick(guid) }
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    FlagBadge(flag, name, size = 36, selected = selected)
                    Spacer(Modifier.width(14.dp))
                    Text(title, color = if (selected) BrizNeon else BrizText, fontSize = 17.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                }
            }
        }
        // на телевизоре пульт сразу стоит на текущем сервере
        if (rememberIsTv() && servers.any { it.first == selectedGuid }) {
            LaunchedEffect(Unit) { runCatching { selectedFocus.requestFocus() } }
        }
    }
}

private fun bytes(n: Long): String {
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var v = n.toDouble()
    var i = 0
    while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
    return if (i == 0) "$n B" else String.format(Locale.getDefault(), "%.1f %s", v, units[i])
}
