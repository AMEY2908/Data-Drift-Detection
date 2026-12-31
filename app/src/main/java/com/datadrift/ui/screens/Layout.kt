package com.datadrift.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.ui.viewmodel.*
import com.datadrift.data.model.DriftResult


internal val palette @Composable get() = MaterialTheme.colorScheme
internal fun number(n: Double): String = java.lang.String.format(java.util.Locale.US,
    if (kotlin.math.abs(n)>=100000 || n!=0.0 && kotlin.math.abs(n)<0.001) "%.3g" else "%.3f",n)
internal fun DriftResult.score() = if (issue == null) number(psi) else "—"
internal fun DriftResult.extra() = issue ?: wasserstein?.let { "W₁  "+number(it) } ?: "JS  "+number(jsBits ?: 0.0)+" bits"

@Composable internal fun tone(level: String): Color {
    val dark = palette.background.luminance()<0.4f
    return when(level) {
        "High" -> palette.error
        "Medium" -> if (dark) Color(0xFFFFA95C) else Color(0xFFA84300)
        "Low" -> if (dark) Color(0xFFF0DC6A) else Color(0xFF6F5B00)
        "Not compared" -> palette.onSurfaceVariant
        else -> palette.primary
    }
}

// File colours stay separate from severity colours and pass colour-blind checks on both surfaces.
internal val referenceTint @Composable get() =
    if (palette.background.luminance()<0.4f) Color(0xFF3987E5) else Color(0xFF2A78D6)
internal val currentTint @Composable get() =
    if (palette.background.luminance()<0.4f) Color(0xFFD55181) else Color(0xFFC2378F)

@Composable internal fun Panel(onClick: (() -> Unit)? = null, modifier: Modifier = Modifier, body: @Composable ColumnScope.() -> Unit) {
    Surface(modifier=modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),
        border=BorderStroke(1.dp,palette.outlineVariant)) {
        Column(Modifier.then(if(onClick!=null) Modifier.clickable(onClick=onClick) else Modifier)
            .padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=body)
    }
}

/**
 * Runs from 0 to 1 once, when a chart first appears. Read it only while drawing, so each frame
 * redraws without recomposing. Android's "Remove animations" setting makes it jump to 1.
 */
@Composable internal fun reveal(): State<Float> {
    var played by rememberSaveable { mutableStateOf(false) }
    val value=remember { Animatable(if(played) 1f else 0f) }
    LaunchedEffect(Unit) {
        played=true
        value.animateTo(1f,tween(450))
    }
    return value.asState()
}

/** Horizontal bar with a square start and a rounded end. */
@Composable internal fun Bar(fraction:Float,tint:Color,modifier:Modifier=Modifier) {
    val shown=reveal()
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        val width=size.width*fraction.coerceIn(0f,1f)*shown.value
        val radius=CornerRadius(minOf(4.dp.toPx(),width/2))
        if(width>0f) drawPath(Path().apply {
            addRoundRect(RoundRect(Rect(0f,0f,width,size.height),topRight=radius,bottomRight=radius))
        },tint)
    }
}
@Composable internal fun Heading(s:String) = Text(s,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
@Composable internal fun Note(s:String) = Text(s,color=palette.onSurfaceVariant,style=MaterialTheme.typography.bodyMedium)
@Composable internal fun Metric(label:String,value:String,color:Color=palette.onSurface) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(label,Modifier.weight(1f),color=palette.onSurfaceVariant)
        Text(value,Modifier.weight(1f),color=color,fontWeight=FontWeight.SemiBold,textAlign=androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable internal fun Page(title:String,back:(()->Unit)?=null,action:@Composable ()->Unit={},body:LazyListScope.()->Unit) {
    Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally) {
        Row(Modifier.widthIn(max=680.dp).fillMaxWidth().padding(horizontal=10.dp).heightIn(min=60.dp),
            verticalAlignment=Alignment.CenterVertically) {
            if(back!=null) IconButton(onClick=back) { Icon(Icons.AutoMirrored.Filled.ArrowBack,"Back") }
            else Icon(Icons.Default.GraphicEq,null,Modifier.padding(horizontal=8.dp),tint=palette.primary)
            Text(title,Modifier.weight(1f),fontSize=21.sp,fontWeight=FontWeight.Bold)
            action()
        }
        LazyColumn(Modifier.widthIn(max=680.dp).fillMaxSize(),
            contentPadding=PaddingValues(18.dp,8.dp,18.dp,32.dp),
            verticalArrangement=Arrangement.spacedBy(14.dp),content=body)
    }
}

@Composable internal fun Waves(modifier:Modifier) {
    Canvas(modifier) {
        repeat(2) { k ->
            val line=Path()
            for(i in 0..120) {
                val x=i/120f
                val z=(x-0.36f-0.27f*k)/(0.14f+0.022f*k)
                val y=size.height*(0.93f-(0.84f-0.14f*k)*kotlin.math.exp(-z*z/2))
                if(i==0) line.moveTo(0f,y) else line.lineTo(x*size.width,y)
            }
            val c=if(k==0) Color(0xFF5AA2F0) else Color(0xFFE56AAE)
            drawPath(line,c,style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            line.lineTo(size.width,size.height)
            line.lineTo(0f,size.height)
            line.close()
            drawPath(line,Brush.verticalGradient(listOf(c.copy(alpha=.38f),Color.Transparent)))
        }
    }
}
