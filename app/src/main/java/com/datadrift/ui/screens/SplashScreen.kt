package com.datadrift.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.BuildConfig
import com.datadrift.ui.viewmodel.*


@Composable fun SplashScreen(onSplashComplete: () -> Unit) {
    val next by rememberUpdatedState(onSplashComplete)
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(650); next() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        Box(Modifier.size(96.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xFF122748))) {
            Waves(Modifier.fillMaxSize().padding(12.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("DataDrift",fontSize=30.sp,fontWeight=FontWeight.Bold)
        Note("v"+BuildConfig.VERSION_NAME)
    }
}
