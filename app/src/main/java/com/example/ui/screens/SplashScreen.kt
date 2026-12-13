package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.config.AppConfig
import com.example.ui.components.AppLogoView
import com.example.ui.components.NeonLogoGlowAura
import com.example.ui.components.SakuraPetalOverlay
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBackdropBrush
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite

@Composable
fun SplashScreen(
    tagline: String,
    petalCount: Int = 20
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBackdropBrush),
        contentAlignment = Alignment.Center
    ) {
        SakuraPetalOverlay(petalCount = petalCount)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                NeonLogoGlowAura(size = 186.dp, pulse = true)
                AppLogoView(size = 112.dp, cornerRadius = 24.dp)
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = AppConfig.APP_NAME,
                style = MaterialTheme.typography.headlineLarge,
                color = StarlightWhite,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = tagline,
                style = MaterialTheme.typography.bodyLarge,
                color = SakuraPink,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(28.dp))

            LinearProgressIndicator(
                color = NeonMagenta,
                trackColor = StarlightWhite.copy(alpha = 0.14f),
                modifier = Modifier
                    .width(190.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
            )

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Loading galaxy...",
                style = MaterialTheme.typography.labelSmall,
                color = LavenderMuted
            )
        }
    }
}
