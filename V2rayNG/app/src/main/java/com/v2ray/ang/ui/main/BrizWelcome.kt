package com.v2ray.ang.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import com.v2ray.ang.util.Utils

/** Бриз: первый запуск — серверов ещё нет. Облачко, «Вставить ссылку-подписку», QR-код и где взять подписку. */
@Composable
fun BrizWelcome(contentPadding: PaddingValues, onAction: (MainAction) -> Unit, onTvSubscription: (String) -> Unit) {
    val context = LocalContext.current
    if (rememberIsTv()) {
        // телевизор: вставить ссылку нечем — сразу QR-код, подписку подтверждают с телефона
        Box(
            modifier = Modifier.fillMaxSize().background(BrizNight).padding(contentPadding).padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center
        ) { TvLinkPanel(onSubscription = onTvSubscription, modifier = Modifier.fillMaxWidth()) }
        return
    }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrizNight)
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.briz_logo),
            contentDescription = null,
            modifier = Modifier.width(150.dp)
        )
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.app_name), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = BrizText)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.briz_tagline), textAlign = TextAlign.Center, color = BrizNeon, fontSize = 15.sp)
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.briz_welcome_text),
            textAlign = TextAlign.Center,
            color = BrizDim,
            fontSize = 15.sp,
            modifier = Modifier.widthIn(max = 420.dp)
        )
        Spacer(Modifier.height(28.dp))
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onAction(MainAction.ImportClipboard) },
                shape = shape,
                colors = ButtonDefaults.buttonColors(containerColor = BrizBlue, contentColor = BrizText),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_briz_paste_24dp), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.briz_welcome_paste), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                }
            }
            OutlinedButton(
                onClick = { onAction(MainAction.ImportQRcode) },
                shape = shape,
                border = BorderStroke(1.dp, BrizLine),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BrizText),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_scan_24dp), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.briz_welcome_scan), fontSize = 16.sp)
                }
            }
        }
        // Бриз: в версии для Google Play нет ссылок на покупку мимо Google Play (правило магазина)
        if (!BuildConfig.PLAY_BUILD) {
            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.briz_welcome_no_sub), textAlign = TextAlign.Center, color = BrizDim, fontSize = 14.sp)
            TextButton(onClick = { Utils.openUri(context, AppConfig.BRIZ_BOT) }) {
                Text(stringResource(R.string.briz_welcome_bot), color = BrizNeon)
            }
            TextButton(onClick = { Utils.openUri(context, AppConfig.BRIZ_CABINET_URL) }) {
                Text(stringResource(R.string.briz_welcome_site), color = BrizNeon)
            }
        }
    }
}
