package com.example.notifications

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.R
import com.example.audio.AdhanPlaybackTracker
import com.example.domain.model.AppThemeMode
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavyDeep
import com.example.ui.theme.NoorNavySurface
import com.example.ui.theme.NoorTheme

/**
 * Full-screen lock-screen Activity triggered by the Adhan notification's `fullScreenIntent`
 * displaying large, clear Arabic prayer name, muezzin name, a prominent "إيقاف الأذان" button,
 * and a "خفض الصوت" button that lowers the active Adhan volume without closing the alert.
 */
class AdhanAlertActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenDisplay()

        val prayerNameAr = intent?.getStringExtra(EXTRA_PRAYER_NAME_AR) ?: "الصلاة"
        val cityNameAr = intent?.getStringExtra(EXTRA_CITY_NAME_AR).orEmpty()
        val muezzinNameAr = intent?.getStringExtra(EXTRA_MUEZZIN_NAME_AR).orEmpty()
        val isTestAdhan = intent?.getBooleanExtra(EXTRA_IS_TEST_ADHAN, false) ?: false

        setContent {
            val isAdhanActive by AdhanPlaybackTracker.isAdhanActiveFlow.collectAsStateWithLifecycle()
            var sawActivePlayback by remember { mutableStateOf(false) }
            var volumeLowered by remember { mutableStateOf(false) }

            LaunchedEffect(isAdhanActive) {
                if (isAdhanActive) {
                    sawActivePlayback = true
                } else if (sawActivePlayback) {
                    finish()
                }
            }

            NoorTheme(themeMode = AppThemeMode.DARK) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(NoorNavyDeep, NoorNavySurface, NoorNavyDeep),
                            ),
                        )
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .testTag("adhan_fullscreen_alert_card"),
                        shape = RoundedCornerShape(28.dp),
                        color = NoorNavySurface.copy(alpha = 0.96f),
                        border = BorderStroke(1.5.dp, NoorGold.copy(alpha = 0.75f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = NoorGold.copy(alpha = 0.16f),
                                border = BorderStroke(1.5.dp, NoorGold),
                                modifier = Modifier.size(88.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.NotificationsActive,
                                        contentDescription = null,
                                        tint = NoorGoldLight,
                                        modifier = Modifier.size(44.dp),
                                    )
                                }
                            }

                            Text(
                                text = if (isTestAdhan) {
                                    "تجربة الأذان التلقائي"
                                } else {
                                    stringResource(R.string.adhan_alert_now_title)
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = NoorGoldLight,
                                textAlign = TextAlign.Center,
                            )

                            Text(
                                text = if (isTestAdhan) {
                                    "الأذان يعمل بنجاح في الخلفية"
                                } else {
                                    "صلاة $prayerNameAr"
                                },
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 36.sp,
                                    lineHeight = 44.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("adhan_fullscreen_prayer_name"),
                            )

                            if (muezzinNameAr.isNotBlank()) {
                                Text(
                                    text = "بصوت $muezzinNameAr",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NoorGoldLight,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("adhan_fullscreen_muezzin_name"),
                                )
                            }

                            if (cityNameAr.isNotBlank()) {
                                Text(
                                    text = cityNameAr,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White.copy(alpha = 0.8f),
                                    textAlign = TextAlign.Center,
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Button(
                                onClick = {
                                    runCatching {
                                        AdhanPlaybackService.stopAdhan(this@AdhanAlertActivity)
                                        PrayerAlertReceiver.cancelAllPrayerNotifications(this@AdhanAlertActivity)
                                    }
                                    finish()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .testTag("adhan_fullscreen_stop_button"),
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = Color.White,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = null,
                                    modifier = Modifier.size(26.dp),
                                )
                                Spacer(modifier = Modifier.size(10.dp))
                                Text(
                                    text = stringResource(R.string.adhan_stop_alarm_button),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    AdhanPlaybackService.lowerVolume(this@AdhanAlertActivity)
                                    volumeLowered = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("adhan_fullscreen_lower_volume_button"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.5.dp, NoorGold.copy(alpha = 0.85f)),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                                    contentDescription = null,
                                    tint = NoorGoldLight,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = stringResource(
                                        if (volumeLowered) {
                                            R.string.adhan_lower_volume_done
                                        } else {
                                            R.string.adhan_lower_volume_button
                                        },
                                    ),
                                    color = NoorGoldLight,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        startActivity(
                                            Intent(this@AdhanAlertActivity, MainActivity::class.java).apply {
                                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                            },
                                        )
                                    }
                                    finish()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("adhan_fullscreen_open_app_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.55f)),
                            ) {
                                Text(
                                    text = stringResource(R.string.adhan_alert_open_app_button),
                                    color = NoorGoldLight,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun configureLockScreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            keyguardManager?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        const val EXTRA_PRAYER_NAME_AR = "extra_alert_prayer_name_ar"
        const val EXTRA_CITY_NAME_AR = "extra_alert_city_name_ar"
        const val EXTRA_MUEZZIN_NAME_AR = "extra_alert_muezzin_name_ar"
        const val EXTRA_IS_TEST_ADHAN = "extra_alert_is_test_adhan"

        fun createIntent(
            context: Context,
            prayerNameAr: String,
            cityNameAr: String,
            muezzinNameAr: String?,
            isTestAdhan: Boolean,
        ): Intent {
            return Intent(context.applicationContext, AdhanAlertActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_USER_ACTION
                putExtra(EXTRA_PRAYER_NAME_AR, prayerNameAr)
                putExtra(EXTRA_CITY_NAME_AR, cityNameAr)
                putExtra(EXTRA_MUEZZIN_NAME_AR, muezzinNameAr.orEmpty())
                putExtra(EXTRA_IS_TEST_ADHAN, isTestAdhan)
            }
        }
    }
}
