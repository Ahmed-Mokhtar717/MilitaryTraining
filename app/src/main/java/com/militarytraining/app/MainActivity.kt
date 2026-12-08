package com.militarytraining.app

import android.Manifest
import android.content.Context
import android.media.ToneGenerator
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

private val MilitaryGreen = Color(0xFF244B37)
private val DeepGreen = Color(0xFF14291F)
private val Orange = Color(0xFFFF8A32)
private val SurfaceDark = Color(0xFF202923)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MilitaryApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MilitaryApp() {
    val context = LocalContext.current
    val db = remember { TrainingDatabase.get(context) }
    val sessions by db.sessionDao().observeAll().collectAsState(initial = emptyList())
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var dark by remember { mutableStateOf(prefs.getBoolean("dark", true)) }
    var screen by remember { mutableStateOf("home") }
    var selectedDay by remember { mutableStateOf(WorkoutData.days.first()) }
    var selectedExercise by remember { mutableStateOf<Exercise?>(null) }
    var userName by remember { mutableStateOf(prefs.getString("name", "") ?: "") }
    var sound by remember { mutableStateOf(prefs.getBoolean("sound", true)) }
    var notifications by remember { mutableStateOf(prefs.getBoolean("notifications", true)) }
    var restOverride by remember { mutableIntStateOf(prefs.getInt("rest", 0)) }
    val scope = rememberCoroutineScope()
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val scheme = if (dark) darkColorScheme(primary = Color(0xFF79A989), secondary = Orange,
        background = DeepGreen, surface = SurfaceDark) else lightColorScheme(primary = MilitaryGreen, secondary = Orange)
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
            Scaffold(containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        title = { Text("التدريب العسكري", fontWeight = FontWeight.Bold) },
                        navigationIcon = { Icon(Icons.Default.Shield, null, tint = Orange, modifier = Modifier.padding(start = 12.dp)) },
                        actions = { IconButton(onClick = { screen = "settings" }) { Icon(Icons.Default.Settings, "الإعدادات") } },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                    )
                },
                bottomBar = {
                    NavigationBar {
                        NavigationBarItem(selected = screen == "home", onClick = { screen = "home" }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("الرئيسية") })
                        NavigationBarItem(selected = screen == "schedule", onClick = { screen = "schedule" }, icon = { Icon(Icons.Default.CalendarMonth, null) }, label = { Text("الجدول") })
                        NavigationBarItem(selected = screen == "history", onClick = { screen = "history" }, icon = { Icon(Icons.Default.EmojiEvents, null) }, label = { Text("الإنجازات") })
                        NavigationBarItem(selected = screen == "calendar", onClick = { screen = "calendar" }, icon = { Icon(Icons.Default.DateRange, null) }, label = { Text("التقويم") })
                    }
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    when (screen) {
                        "home" -> HomeScreen(userName, sessions.size, sessions.map { it.day }.distinct().size,
                            onStart = { selectedDay = todayWorkout(); screen = if (selectedDay.exercises.isEmpty()) "schedule" else "warmup" },
                            onSchedule = { screen = "schedule" }, onHistory = { screen = "history" })
                        "schedule" -> ScheduleScreen { day -> selectedDay = day; screen = if (day.exercises.isEmpty()) "schedule" else "detailDay" }
                        "detailDay" -> DayScreen(selectedDay, onExercise = { selectedExercise = it; screen = "exercise" },
                            onStart = { screen = "warmup" }, onBack = { screen = "schedule" })
                        "exercise" -> selectedExercise?.let { ExerciseScreen(it) }
                        "warmup" -> WarmupScreen(onSkip = { screen = "session" }, onDone = { screen = "session" })
                        "session" -> SessionScreen(selectedDay, restOverride, sound,
                            onFinish = { sets, reps, duration ->
                                scope.launch { db.sessionDao().insert(TrainingSession(day = selectedDay.day,
                                    completedAt = System.currentTimeMillis(), durationSeconds = duration,
                                    completedSets = sets, completedReps = reps)) }
                                context.getSharedPreferences("active_session", Context.MODE_PRIVATE).edit().clear().apply()
                                screen = "home"
                            }, onCancel = {
                                context.getSharedPreferences("active_session", Context.MODE_PRIVATE).edit().clear().apply()
                                screen = "home"
                            })
                        "history" -> HistoryScreen(sessions, onClear = { scope.launch { db.sessionDao().clear() } })
                        "calendar" -> CalendarScreen(sessions)
                        "settings" -> SettingsScreen(userName, sound, notifications, dark, restOverride,
                            onName = { userName = it; prefs.edit().putString("name", it).apply() },
                            onSound = { sound = it; prefs.edit().putBoolean("sound", it).apply() },
                            onNotifications = {
                                notifications = it; prefs.edit().putBoolean("notifications", it).apply()
                                if (it) {
                                    if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, java.util.concurrent.TimeUnit.HOURS).build()
                                    WorkManager.getInstance(context).enqueueUniquePeriodicWork("daily_training_reminder",
                                        ExistingPeriodicWorkPolicy.UPDATE, request)
                                } else WorkManager.getInstance(context).cancelUniqueWork("daily_training_reminder")
                            },
                            onDark = { dark = it; prefs.edit().putBoolean("dark", it).apply() },
                            onRest = { restOverride = it; prefs.edit().putInt("rest", it).apply() })
                    }
                }
            }
        }
    }
}

private fun todayWorkout(): WorkoutDay {
    val day = when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
        Calendar.SATURDAY -> "السبت"; Calendar.SUNDAY -> "الأحد"; Calendar.MONDAY -> "الإثنين"
        Calendar.TUESDAY -> "الثلاثاء"; Calendar.WEDNESDAY -> "الأربعاء"; Calendar.THURSDAY -> "الخميس"
        else -> "الجمعة"
    }
    return WorkoutData.days.first { it.day == day }
}

@Composable
fun HomeScreen(name:String, total:Int, days:Int, onStart:()->Unit, onSchedule:()->Unit, onHistory:()->Unit) {
    val today = todayWorkout()
    val completed = WorkoutData.days.count { d -> d.exercises.isNotEmpty() && d.day in WorkoutData.days.take(6).map { it.day } }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MilitaryGreen), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("جاهز للمهمة؟", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text(if (name.isBlank()) "ابدأ تدريبك اليوم بخطوة ثابتة." else "مرحبًا $name، ابدأ تدريبك اليوم.", color = Color.White.copy(alpha=.85f))
                    Spacer(Modifier.height(18.dp))
                    Text("اليوم: ${today.day}", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(today.focus, color = Color.White)
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = onStart, colors = ButtonDefaults.buttonColors(containerColor = Orange)) {
                        Icon(Icons.Default.PlayArrow, null); Text("بدء التدريب")
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("الجلسات المكتملة", total.toString(), Modifier.weight(1f))
                StatCard("أيام مسجلة", days.toString(), Modifier.weight(1f))
            }
        }
        item {
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("برنامج الأسبوع", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { (total / 6f).coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth(), color = Orange)
                    Text("عدد الجلسات: $total من 6 جلسات", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { Button(onClick = onSchedule, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.CalendarMonth, null); Text("جدول التدريبات") } }
        item { OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.EmojiEvents, null); Text("سجل الإنجازات") } }
        item { Text("تذكير: الجودة أهم من عدد التكرارات. توقف عند الألم الحاد أو الدوخة.", color = MaterialTheme.colorScheme.secondary) }
    }
}

@Composable fun StatCard(title:String,value:String,modifier:Modifier=Modifier) {
    Card(modifier) { Column(Modifier.padding(16.dp)) { Text(value, fontSize=25.sp, fontWeight=FontWeight.Bold, color=Orange); Text(title, style=MaterialTheme.typography.bodySmall) } }
}

@Composable
fun ScheduleScreen(onDay:(WorkoutDay)->Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item { Text("البرنامج الأسبوعي", fontSize=22.sp, fontWeight=FontWeight.Bold) }
        items(WorkoutData.days) { day ->
            Card(Modifier.fillMaxWidth().clickable { onDay(day) }) {
                Row(Modifier.padding(16.dp), verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(day.day, fontWeight=FontWeight.Bold, fontSize=18.sp); Text(day.focus, style=MaterialTheme.typography.bodySmall) }
                    Text(if (day.exercises.isEmpty()) "استشفاء" else "${day.exercises.size} تمارين", color=Orange)
                    Icon(Icons.Default.ChevronLeft, null)
                }
            }
        }
    }
}

@Composable
fun DayScreen(day:WorkoutDay,onExercise:(Exercise)->Unit,onStart:()->Unit,onBack:()->Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item { Text(day.day, fontSize=25.sp, fontWeight=FontWeight.Bold); Text(day.focus, color=Orange); Text("الراحة: ${day.restText}") }
        items(day.exercises) { e ->
            Card(Modifier.fillMaxWidth().clickable { onExercise(e) }) {
                Row(Modifier.padding(14.dp), verticalAlignment=Alignment.CenterVertically) {
                    ExerciseAnimation(e.id, Modifier.size(76.dp))
                    Column(Modifier.weight(1f).padding(start=12.dp)) {
                        Text(e.name, fontWeight=FontWeight.Bold)
                        Text("${e.sets} مجموعات × ${e.reps} ${e.unit}", style=MaterialTheme.typography.bodySmall)
                    }
                    Icon(Icons.Default.ChevronLeft, null)
                }
            }
        }
        if (day.exercises.isNotEmpty()) item { Button(onClick=onStart, modifier=Modifier.fillMaxWidth()) { Text("ابدأ تدريب ${day.day}") } }
        else item { Text("خصص هذا اليوم للراحة والنوم الجيد والحركة الخفيفة.") }
        item { TextButton(onClick=onBack) { Text("العودة إلى الجدول") } }
    }
}

@Composable
fun ExerciseScreen(e:Exercise) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item { Text(e.name, fontSize=24.sp, fontWeight=FontWeight.Bold) }
        item { Card(Modifier.fillMaxWidth()) { ExerciseAnimation(e.id, Modifier.fillMaxWidth().height(220.dp)) } }
        item { Text("طريقة الأداء", fontWeight=FontWeight.Bold, fontSize=18.sp); Text(e.how) }
        item { Text("وضعية البداية", fontWeight=FontWeight.Bold); Text(e.startPosition) }
        item { Text("خطوات الحركة", fontWeight=FontWeight.Bold); Text(e.movement) }
        item { Text("الأخطاء الشائعة", fontWeight=FontWeight.Bold); Text(e.errors) }
        item { Text("العضلات المستهدفة", fontWeight=FontWeight.Bold); Text(e.muscles) }
        item { Text("الجرعة المقترحة", fontWeight=FontWeight.Bold); Text("${e.sets} مجموعات × ${e.reps} ${e.unit} — راحة ${e.rest} ثانية") }
        item { Text("حافظ على أداء صحيح ومدى حركة مريح، ولا تجبر جسمك على تجاوز قدرته. توقف عند الألم الحاد أو الدوخة.", color=Orange) }
    }
}

@Composable
fun ExerciseAnimation(id:String, modifier:Modifier=Modifier) {
    var playing by remember(id) { mutableStateOf(true) }
    val transition = rememberInfiniteTransition(label="exercise")
    val phase by transition.animateFloat(initialValue=0f,targetValue=1f,
        animationSpec=infiniteRepeatable(tween(1700,easing=FastOutSlowInEasing),RepeatMode.Reverse),label="phase")
    val p = if (playing) phase else 0.35f
    Column(modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp)).padding(8.dp),
        horizontalAlignment=Alignment.CenterHorizontally) {
        Canvas(Modifier.weight(1f).fillMaxWidth()) {
            val cx=size.width/2
            val base=size.height*.78f
            val amplitude=sin(p*PI).toFloat()
            val push = id.contains("push") || id=="diamond" || id=="widepush" || id=="declinepush" || id=="slowpush"
            val squat = id.contains("squat") || id=="lunge"
            val plank = id.contains("plank") || id=="shouldertap"
            val headX = if (push || plank) cx-38f else cx
            val headY = if (push || plank) base-65f-amplitude*5 else base-120f+amplitude*15
            val lineColor=Color(0xFF9BC7A7)
            drawCircle(Orange, 13f, Offset(headX,headY))
            if (push || plank) {
                drawLine(lineColor,Offset(headX+10,headY+10),Offset(cx+22,base-32-amplitude*20),9f,cap=StrokeCap.Round)
                drawLine(lineColor,Offset(cx+22,base-32-amplitude*20),Offset(cx+62,base-12),8f,cap=StrokeCap.Round)
                drawLine(lineColor,Offset(cx+62,base-12),Offset(cx+78,base+4),7f,cap=StrokeCap.Round)
                drawLine(lineColor,Offset(cx+5,base-45-amplitude*18),Offset(cx+18,base-5),7f,cap=StrokeCap.Round)
                drawLine(lineColor,Offset(cx+18,base-5),Offset(cx+36,base+5),7f,cap=StrokeCap.Round)
            } else {
                val hip=Offset(cx,base-65+if(squat) amplitude*15 else 0f)
                drawLine(lineColor,Offset(cx,headY+14),hip,9f,cap=StrokeCap.Round)
                drawLine(lineColor,hip,Offset(cx-25,base-12+amplitude*18),8f,cap=StrokeCap.Round)
                drawLine(lineColor,Offset(cx-25,base-12+amplitude*18),Offset(cx-22,base+8),7f,cap=StrokeCap.Round)
                drawLine(lineColor,hip,Offset(cx+25,base-12+amplitude*18),8f,cap=StrokeCap.Round)
                drawLine(lineColor,Offset(cx+25,base-12+amplitude*18),Offset(cx+28,base+8),7f,cap=StrokeCap.Round)
                drawLine(lineColor,Offset(cx,headY+25),Offset(cx-32,headY+55+amplitude*18),7f,cap=StrokeCap.Round)
                drawLine(lineColor,Offset(cx,headY+25),Offset(cx+32,headY+55-amplitude*18),7f,cap=StrokeCap.Round)
            }
            drawLine(Color.Gray,Offset(12f,base+10),Offset(size.width-12f,base+10),3f)
            if (playing) {
                drawArc(Orange,180f,180f,false,topLeft=Offset(size.width-35,8f),size=androidx.compose.ui.geometry.Size(24f,24f),style=Stroke(3f))
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("حركة توضيحية محلية", style=MaterialTheme.typography.labelSmall, modifier=Modifier.weight(1f))
            IconButton(onClick={playing=!playing}) { Icon(if(playing) Icons.Default.Pause else Icons.Default.PlayArrow, if(playing) "إيقاف الحركة" else "تشغيل الحركة") }
        }
    }
}

@Composable
fun WarmupScreen(onSkip:()->Unit,onDone:()->Unit) {
    val warmups=listOf("دوران الذراعين","دوران الحوض","الجري الخفيف في المكان")
    var index by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableIntStateOf(100) }
    var running by remember { mutableStateOf(true) }
    LaunchedEffect(running,index) {
        while(running && seconds>0) { delay(1000); seconds-- }
        if(running && seconds==0) { if(index<2) { index++; seconds=100 } else onDone() }
    }
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.spacedBy(18.dp)) {
        Text("الإحماء — 5 دقائق",fontSize=24.sp,fontWeight=FontWeight.Bold)
        Text(warmups[index],fontSize=20.sp,color=Orange)
        ExerciseAnimation(listOf("shoulder","squat","highknees")[index],Modifier.fillMaxWidth().weight(1f))
        Text("%02d:%02d".format(seconds/60,seconds%60),fontSize=42.sp,fontWeight=FontWeight.Bold)
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Button(onClick={running=!running}) { Text(if(running) "إيقاف مؤقت" else "استئناف") }
            OutlinedButton(onClick=onSkip) { Text("تخطي الإحماء") }
        }
    }
}

@Composable
fun SessionScreen(day:WorkoutDay,restOverride:Int,sound:Boolean,onFinish:(Int,Int,Long)->Unit,onCancel:()->Unit) {
    val exercises=day.exercises
    val context = LocalContext.current
    val saved = remember(day.day) { context.getSharedPreferences("active_session", Context.MODE_PRIVATE) }
    val hasSaved = remember(day.day) { saved.getBoolean("active", false) && saved.getString("day", "") == day.day }
    var exerciseIndex by remember(day.day) { mutableIntStateOf(if (hasSaved) saved.getInt("exercise", 0) else 0) }
    var setIndex by remember(day.day) { mutableIntStateOf(if (hasSaved) saved.getInt("set", 1) else 1) }
    var completedSets by remember(day.day) { mutableIntStateOf(if (hasSaved) saved.getInt("sets", 0) else 0) }
    var completedReps by remember(day.day) { mutableIntStateOf(if (hasSaved) saved.getInt("reps", 0) else 0) }
    var currentReps by remember(day.day) { mutableIntStateOf(if (hasSaved) saved.getInt("currentReps", exercises.firstOrNull()?.reps ?: 0) else exercises.firstOrNull()?.reps ?: 0) }
    var restLeft by remember(day.day) { mutableIntStateOf(if (hasSaved) saved.getInt("rest", 0) else 0) }
    var paused by remember { mutableStateOf(false) }
    var started by remember(day.day) { mutableLongStateOf(if (hasSaved) saved.getLong("started", System.currentTimeMillis()) else System.currentTimeMillis()) }
    var elapsed by remember(day.day) { mutableLongStateOf(if (hasSaved) saved.getLong("elapsed", 0L) else 0L) }
    var repTarget by remember(day.day) { mutableIntStateOf(if (hasSaved) saved.getInt("target", exercises.firstOrNull()?.reps ?: 0) else exercises.firstOrNull()?.reps ?: 0) }
    SideEffect {
        saved.edit().putBoolean("active", true).putString("day", day.day)
            .putInt("exercise", exerciseIndex).putInt("set", setIndex)
            .putInt("sets", completedSets).putInt("reps", completedReps)
            .putInt("currentReps", currentReps).putInt("rest", restLeft)
            .putInt("target", repTarget).putLong("started", started)
            .putLong("elapsed", elapsed).apply()
    }
    val e=exercises.getOrNull(exerciseIndex)
    LaunchedEffect(paused,restLeft) {
        while(!paused && restLeft>0) { delay(1000); restLeft-- }
        if(!paused && restLeft==0 && sound) {
            try { ToneGenerator(AudioManager.STREAM_NOTIFICATION,80).startTone(ToneGenerator.TONE_PROP_BEEP,250) } catch (_:Exception) {}
        }
    }
    LaunchedEffect(paused) {
        while(!paused) { delay(1000); elapsed++ }
    }
    if(e==null) {
        LaunchedEffect(Unit) { onFinish(completedSets,completedReps,elapsed) }
        return
    }
    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("تنفيذ التدريب: ${day.day}",fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
            TextButton(onClick=onCancel) { Text("إنهاء") }
        }
        LinearProgressIndicator(progress={ (exerciseIndex.toFloat()/exercises.size).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth())
        Text("التمرين ${exerciseIndex+1} من ${exercises.size}",color=Orange)
        Text(e.name,fontSize=22.sp,fontWeight=FontWeight.Bold)
        ExerciseAnimation(e.id,Modifier.fillMaxWidth().weight(1f))
        Text("المجموعة $setIndex من ${e.sets}  •  الهدف: $repTarget ${e.unit}",fontSize=18.sp,fontWeight=FontWeight.SemiBold)
        if(restLeft>0) {
            Text("وقت الراحة",color=Orange,fontSize=18.sp)
            Text("%02d:%02d".format(restLeft/60,restLeft%60),fontSize=38.sp,fontWeight=FontWeight.Bold)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick={restLeft=0}) { Text("تخطي الراحة") }
                OutlinedButton(onClick={restLeft+=30}) { Text("+30 ثانية") }
            }
        } else {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("التكرارات الفعلية",modifier=Modifier.weight(1f))
                IconButton(onClick={currentReps=(currentReps-1).coerceAtLeast(0)}) { Icon(Icons.Default.Remove,null) }
                Text("$currentReps",fontSize=24.sp,fontWeight=FontWeight.Bold)
                IconButton(onClick={currentReps++}) { Icon(Icons.Default.Add,null) }
            }
            Button(onClick={
                completedSets++; completedReps+=currentReps
                if(setIndex<e.sets) { setIndex++; currentReps=repTarget; restLeft=restOverride.takeIf{it>0} ?: e.rest }
                else {
                    if(exerciseIndex<exercises.lastIndex) {
                        exerciseIndex++; setIndex=1
                        repTarget=exercises[exerciseIndex].reps; currentReps=repTarget
                        restLeft=restOverride.takeIf{it>0} ?: e.rest
                    } else onFinish(completedSets,completedReps,elapsed)
                }
            },modifier=Modifier.fillMaxWidth()) { Text("إكمال المجموعة") }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick={paused=!paused},modifier=Modifier.weight(1f)) { Text(if(paused) "استئناف" else "إيقاف مؤقت") }
            OutlinedButton(onClick={onCancel},modifier=Modifier.weight(1f)) { Text("إنهاء التدريب") }
        }
        Text("المدة: ${elapsed/60} دقيقة",style=MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun HistoryScreen(sessions:List<TrainingSession>,onClear:()->Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item { Text("سجل الإنجازات",fontSize=24.sp,fontWeight=FontWeight.Bold) }
        item { Text("كل جلسة مكتملة محفوظة على هذا الجهاز.") }
        item { ProgressSummary(sessions) }
        items(sessions) { s ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(s.day,fontWeight=FontWeight.Bold,fontSize=18.sp)
                    Text(SimpleDateFormat("yyyy/MM/dd — HH:mm",Locale.getDefault()).format(Date(s.completedAt)))
                    Text("${s.completedSets} مجموعة • ${s.completedReps} تكرار • ${s.durationSeconds/60} دقيقة")
                }
            }
        }
        if(sessions.isEmpty()) item { Text("لا توجد إنجازات بعد. أكمل أول جلسة لتظهر هنا.") }
        if(sessions.isNotEmpty()) item { TextButton(onClick=onClear) { Text("مسح سجل الإنجازات") } }
    }
}

@Composable
fun CalendarScreen(sessions: List<TrainingSession>) {
    var monthOffset by remember { mutableIntStateOf(0) }
    val calendar = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, monthOffset)
    }
    val year = calendar.get(Calendar.YEAR)
    val month = calendar.get(Calendar.MONTH)
    val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstOffset = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val completedDays = sessions.map {
        val c = Calendar.getInstance().apply { timeInMillis = it.completedAt }
        "${c.get(Calendar.YEAR)}-${c.get(Calendar.MONTH)}-${c.get(Calendar.DAY_OF_MONTH)}"
    }.toSet()
    val today = Calendar.getInstance()
    val todayKey = "${today.get(Calendar.YEAR)}-${today.get(Calendar.MONTH)}-${today.get(Calendar.DAY_OF_MONTH)}"
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("تقويم الالتزام", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { monthOffset-- }) { Icon(Icons.Default.ChevronRight, "الشهر السابق") }
            Text(SimpleDateFormat("MMMM yyyy", Locale("ar")).format(calendar.time), modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            IconButton(onClick = { monthOffset++ }) { Icon(Icons.Default.ChevronLeft, "الشهر التالي") }
        }
        val names = listOf("الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")
        Row(Modifier.fillMaxWidth()) { names.forEach { Text(it.take(2), modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall) } }
        val cells = (0 until firstOffset).map { 0 } + (1..daysInMonth).toList()
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { day ->
                    val key = "$year-$month-$day"
                    val done = day > 0 && key in completedDays
                    val isToday = day > 0 && key == todayKey
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp)
                        .background(if (done) MilitaryGreen else MaterialTheme.colorScheme.surface,
                            RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        if (day > 0) Text(day.toString(), color = if (done) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (isToday || done) FontWeight.Bold else FontWeight.Normal)
                        if (isToday) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).size(4.dp).background(Orange, CircleShape))
                    }
                }
                repeat(7-week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).background(MilitaryGreen, CircleShape)); Spacer(Modifier.width(6.dp)); Text("يوم أُنجز فيه تدريب")
        }
        val monthCount = sessions.count { val c=Calendar.getInstance().apply { timeInMillis=it.completedAt }; c.get(Calendar.YEAR)==year && c.get(Calendar.MONTH)==month }
        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
            Text("إنجاز هذا الشهر", fontWeight = FontWeight.Bold)
            Text("$monthCount جلسة مكتملة", fontSize = 24.sp, color = Orange)
            Text("التقويم يعرض الأيام التي حفظت فيها جلسة تدريب مكتملة.", style = MaterialTheme.typography.bodySmall)
        } }
    }
}

@Composable
fun ProgressSummary(sessions: List<TrainingSession>) {
    val grouped = sessions.groupBy { it.day }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("متابعة تطور الأداء", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (sessions.isEmpty()) Text("أكمل جلستين أو أكثر لبدء مقارنة نتائجك.")
            grouped.forEach { (day, records) ->
                val latestTwo = records.sortedByDescending { it.completedAt }.take(2)
                if (latestTwo.size == 2) {
                    val latest = latestTwo[0]; val previous = latestTwo[1]
                    val delta = latest.completedReps - previous.completedReps
                    val label = when { delta > 0 -> "تحسن +$delta تكرار"; delta < 0 -> "أقل بـ${-delta} تكرار"; else -> "نفس عدد التكرارات" }
                    Text("$day: $label  •  ${latest.completedSets} مجموعة في آخر جلسة",
                        color = if (delta >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                }
            }
            Text("المقارنة تعتمد على مجموع التكرارات المسجلة في كل جلسة لليوم نفسه، وليست قياسًا لكل تمرين منفرد.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun SettingsScreen(name:String,sound:Boolean,notifications:Boolean,dark:Boolean,rest:Int,
                   onName:(String)->Unit,onSound:(Boolean)->Unit,onNotifications:(Boolean)->Unit,
                   onDark:(Boolean)->Unit,onRest:(Int)->Unit) {
    var localName by remember(name) { mutableStateOf(name) }
    Column(Modifier.fillMaxSize().padding(18.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Text("الإعدادات",fontSize=24.sp,fontWeight=FontWeight.Bold)
        OutlinedTextField(value=localName,onValueChange={localName=it;onName(it)},label={Text("الاسم داخل التطبيق")},modifier=Modifier.fillMaxWidth())
        SettingSwitch("الأصوات والتنبيهات الصوتية",sound,onSound)
        SettingSwitch("الإشعارات اليومية",notifications,onNotifications)
        SettingSwitch("الوضع الداكن",dark,onDark)
        Text("مدة الراحة الافتراضية")
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf(0,30,45,60,90).forEach { v ->
                FilterChip(selected=rest==v,onClick={onRest(v)},label={Text(if(v==0) "حسب التمرين" else "$v ث")})
            }
        }
        Text("يمكن تعديل المجموعات والتكرارات من تعريفات البرنامج في النسخة البرمجية. التقدم يكون تدريجيًا وبحسب قدرتك.",style=MaterialTheme.typography.bodySmall)
        Text("تنبيه السلامة: أوقف التدريب عند الألم الحاد أو الدوخة، ولا تتدرب حتى الإنهاك.",color=Orange)
    }
}
@Composable fun SettingSwitch(title:String,checked:Boolean,onChange:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Text(title,modifier=Modifier.weight(1f))
        Switch(checked=checked,onCheckedChange=onChange)
    }
}
