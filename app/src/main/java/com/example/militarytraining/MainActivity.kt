package com.example.militarytraining

import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ArmyGreen = Color(0xFF526B42)
private val Dark = Color(0xFF171C18)
private val Panel = Color(0xFF252D26)
private val Accent = Color(0xFFC4D69A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = WorkoutDb(this)
        setContent { MilitaryApp(db) }
    }
}

@Composable
fun MilitaryApp(db: WorkoutDb) {
    var dayId by remember { mutableIntStateOf(0) }
    var exerciseId by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableStateOf("home") }
    var refresh by remember { mutableIntStateOf(0) }
    val days = remember(refresh) { WorkoutData.withOverrides(db) }
    val selectedDay = days.firstOrNull { it.id == dayId }
    val selectedExercise = days.flatMap { it.exercises }.firstOrNull { it.id == exerciseId }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Accent, secondary = ArmyGreen, background = Dark, surface = Panel,
        onPrimary = Dark, onBackground = Color.White, onSurface = Color.White
    )) {
        Surface(Modifier.fillMaxSize(), color = Dark) {
            when {
                page == "anatomy" -> AnatomyScreen(exerciseId, onBack = { page = "home" })
                page == "edit" && selectedExercise != null -> EditExerciseScreen(selectedExercise, db,
                    onBack = { page = "home"; exerciseId = null; refresh++ })
                page == "warmup" -> WarmupScreen(onBack = { page = "home" })
                selectedExercise != null -> ExerciseScreen(
                    selectedExercise, db,
                    onBack = { exerciseId = null },
                    onEdit = { page = "edit" },
                    onAnatomy = { page = "anatomy" },
                    onDone = { db.markCompleted(selectedExercise, selectedExercise.sets); refresh++; exerciseId = null }
                )
                selectedDay != null -> DayScreen(selectedDay, db, refresh,
                onBack = { dayId = 0 },
                onExercise = { exerciseId = it.id },
                onWarmup = { page = "warmup" },
                onEdit = { exerciseId = it.id; page = "edit" })
                page == "stats" -> StatsScreen(db, onBack = { page = "home" })
                page == "settings" -> SettingsScreen(db, onBack = { page = "home"; refresh++ })
                else -> HomeScreen(db, refresh,
                    onDay = { dayId = it.id },
                    onStats = { page = "stats" }, onSettings = { page = "settings" },
                    onAnatomy = { page = "anatomy" })
            }
        }
    }
}

@Composable
fun Header(title: String, onBack: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) Text("رجوع  ‹", Modifier.clickable { onBack() }.padding(end = 12.dp), color = Accent)
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
fun HomeScreen(db: WorkoutDb, refresh: Int, onDay:(TrainingDay)->Unit, onStats:()->Unit, onSettings:()->Unit, onAnatomy:()->Unit) {
    val days = WorkoutData.withOverrides(db)
    val total = days.sumOf { it.exercises.size }
    val done = db.completedCount()
    val progress = if (total == 0) 0f else done.toFloat()/total
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("MILITARY TRAINING", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("التدريبات العسكرية", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("جاهز للمهمة؟", color = Accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("إنجاز البرنامج الأسبوعي", color = Color.White)
                LinearProgressIndicator(progress = { progress.coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth(), color = Accent)
                Text("$done من $total تمرين مكتمل • ${"%.0f".format(progress*100)}٪", color = Color.LightGray)
                Text("إجمالي المجموعات المكتملة: ${db.completedSets()}", color = Color.LightGray, fontSize = 12.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            SmallAction("الإحصائيات", onStats, Modifier.weight(1f))
            SmallAction("التشريح", onAnatomy, Modifier.weight(1f))
            SmallAction("الإعدادات", onSettings, Modifier.weight(1f))
        }
        Text("جدول المهام الأسبوعي", color = Accent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(days) { day ->
                Card(Modifier.fillMaxWidth().clickable { onDay(day) }, colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(day.day, color = Accent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text(day.focus, color = Color.White, fontSize = 13.sp)
                        }
                        Text(if(day.restDay) "استشفاء" else "${day.exercises.size} تمارين", color = Color.LightGray)
                    }
                }
            }
        }
    }
}

@Composable
fun SmallAction(label:String, action:()->Unit, modifier:Modifier=Modifier) {
    Card(modifier.clickable { action() }, colors = CardDefaults.cardColors(containerColor = ArmyGreen)) {
        Box(Modifier.fillMaxWidth().padding(vertical=12.dp), contentAlignment=Alignment.Center) {
            Text(label, color=Color.White, fontSize=12.sp)
        }
    }
}

@Composable
fun DayScreen(day:TrainingDay, db:WorkoutDb, refresh:Int, onBack:()->Unit, onExercise:(Exercise)->Unit, onWarmup:()->Unit, onEdit:(Exercise)->Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Header(day.day, onBack)
        Text(day.focus, color=Accent, fontSize=18.sp, fontWeight=FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        if(day.restDay) {
            Text("يوم راحة من التدريبات المكثفة.", color=Color.White, fontSize=17.sp)
            Text("• مشي خفيف اختياري\n• إطالات مريحة دون ألم\n• نوم كافٍ وترطيب منتظم\n• تناول وجبات متوازنة\n• لا تعوّض التمارين الفائتة بتحميل زائد", color=Color.LightGray)
        } else {
            Button(onClick=onWarmup, modifier=Modifier.fillMaxWidth()) { Text("بدء الإحماء — 5 دقائق") }
            LazyColumn(verticalArrangement=Arrangement.spacedBy(9.dp)) {
                items(day.exercises) { ex ->
                    val done = remember(ex.id, refresh) { db.isCompleted(ex.id) }
                    Card(colors=CardDefaults.cardColors(containerColor=Panel)) {
                        Column(Modifier.fillMaxWidth().padding(13.dp)) {
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                Text(ex.name, Modifier.weight(1f).clickable { onExercise(ex) }, color=Color.White, fontWeight=FontWeight.Bold)
                                if(done) Text("مكتمل ✓", color=Accent, fontSize=12.sp)
                            }
                            Text("${ex.sets} مجموعات × ${ex.reps} • راحة ${ex.restSeconds} ثانية", color=Color.LightGray, fontSize=12.sp)
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick={ onExercise(ex) }) { Text("تفاصيل وابدأ") }
                                TextButton(onClick={ onEdit(ex) }) { Text("تعديل") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExerciseScreen(ex:Exercise, db:WorkoutDb, onBack:()->Unit, onEdit:()->Unit, onAnatomy:()->Unit, onDone:()->Unit) {
    var set by remember { mutableIntStateOf(1) }
    var seconds by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var resting by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && seconds > 0) {
            delay(1000)
            seconds -= 1
        }
        if (running && seconds <= 0) running = false
    }
    if(showConfirm) AlertDialog(
        onDismissRequest={ showConfirm=false },
        title={ Text("تأكيد إكمال التمرين") },
        text={ Text("هل أكملت التمرين فعلاً؟ سيتم حفظه في سجل الإنجاز.") },
        confirmButton={ TextButton(onClick={ showConfirm=false; onDone() }) { Text("تأكيد") } },
        dismissButton={ TextButton(onClick={ showConfirm=false }) { Text("إلغاء") } }
    )

    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Header(ex.name, onBack)
        Text("العضلات المستهدفة: ${ex.muscles}", color=Accent)
        Text("${ex.sets} مجموعات × ${ex.reps} • راحة ${ex.restSeconds} ثانية", color=Color.White)
        Text(ex.instructions, color=Color.LightGray)
        Text("التنفس: خذ الشهيق أثناء النزول أو التحضير، والزفير أثناء الدفع أو الصعود.", color=Color.LightGray)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Button(onClick=onAnatomy, modifier=Modifier.weight(1f)) { Text("عرض العضلات 3D") }
            OutlinedButton(onClick=onEdit, modifier=Modifier.weight(1f)) { Text("تعديل التمرين") }
        }
        Card(colors=CardDefaults.cardColors(containerColor=Panel)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.spacedBy(9.dp)) {
                Text(if(resting) "وقت الراحة" else "المجموعة الحالية", color=Accent)
                Text(if(resting) "%02d:%02d".format(seconds/60,seconds%60) else "$set / ${ex.sets}", color=Color.White, fontSize=36.sp, fontWeight=FontWeight.Bold)
                if(resting) {
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Button(onClick={ running=!running }) { Text(if(running) "إيقاف مؤقت" else "متابعة") }
                        OutlinedButton(onClick={ running=false; seconds=0; resting=false }) { Text("تخطي الراحة") }
                    }
                    TextButton(onClick={ running=false; seconds=ex.restSeconds; running=true }) { Text("إعادة المؤقت") }
                } else {
                    Button(onClick={
                        if(set < ex.sets) {
                            set += 1
                            resting = true
                            seconds = ex.restSeconds
                            running = seconds > 0
                        } else showConfirm = true
                    }) { Text(if(set < ex.sets) "إنهاء المجموعة وبدء الراحة" else "إنهاء التمرين") }
                }
                if(resting && seconds == 0 && !running) {
                    Button(onClick={ resting=false }) { Text("بدء المجموعة التالية") }
                }
            }
        }
        Text("الأخطاء الشائعة: لا تحبس النفس، ولا تضحي بالمدى الحركي أو استقامة الجسم لزيادة التكرارات.", color=Color.LightGray)
    }
}

@Composable
fun EditExerciseScreen(ex:Exercise, db:WorkoutDb, onBack:()->Unit) {
    var sets by remember { mutableStateOf(ex.sets.toString()) }
    var reps by remember { mutableStateOf(ex.reps) }
    var rest by remember { mutableStateOf(ex.restSeconds.toString()) }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Header("تعديل ${ex.name}", onBack)
        OutlinedTextField(sets, { sets=it.filter(Char::isDigit).take(2) }, label={ Text("عدد المجموعات") }, singleLine=true)
        OutlinedTextField(reps, { reps=it.take(80) }, label={ Text("التكرارات أو المدة") }, singleLine=true)
        OutlinedTextField(rest, { rest=it.filter(Char::isDigit).take(3) }, label={ Text("الراحة بالثواني") }, singleLine=true)
        if(error.isNotBlank()) Text(error, color=Color.Red)
        Button(onClick={
            val s=sets.toIntOrNull(); val r=rest.toIntOrNull()
            if(s==null || s !in 1..20 || r==null || r !in 0..900 || reps.isBlank()) error="أدخل مجموعات 1–20 وراحة 0–900 وتكرارات صحيحة."
            else { db.saveOverride(ex.id,s,reps,r); onBack() }
        }) { Text("حفظ التعديلات") }
        Text("التعديل يؤثر في هذا التمرين فقط، وتبقى بقية التمارين كما هي.", color=Color.LightGray)
    }
}

@Composable
fun WarmupScreen(onBack:()->Unit) {
    val stages = listOf("دوران الذراعين","دوران الحوض","الجري الخفيف في المكان","تحريك الركبتين والكاحلين","تهيئة الجسم للحركة")
    var remaining by remember { mutableIntStateOf(300) }
    var running by remember { mutableStateOf(false) }
    var skipped by remember { mutableIntStateOf(0) }
    LaunchedEffect(running) {
        while(running && remaining>0) { delay(1000); remaining-- }
        if(remaining==0) running=false
    }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Header("الإحماء العسكري", onBack)
        Text("الإحماء الكامل: 5 دقائق", color=Accent)
        Text("%02d:%02d".format(remaining/60,remaining%60), color=Color.White, fontSize=48.sp, fontWeight=FontWeight.Bold)
        LinearProgressIndicator(progress={1f-remaining/300f}, modifier=Modifier.fillMaxWidth())
        stages.forEachIndexed { i, s -> Text("${i+1}. $s", color=if(i==skipped) Accent else Color.White) }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Button(onClick={running=!running}) { Text(if(running) "إيقاف مؤقت" else "بدء / متابعة") }
            OutlinedButton(onClick={running=false;remaining=0}) { Text("تخطي الإحماء") }
        }
    }
}

@Composable
fun StatsScreen(db:WorkoutDb, onBack:()->Unit) {
    val history = remember { db.sessionHistory() }
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Header("الإحصائيات والتقدم", onBack)
        Text("التمارين المكتملة: ${db.completedCount()}", color=Accent, fontSize=21.sp, fontWeight=FontWeight.Bold)
        Text("المجموعات المسجلة: ${db.completedSets()}", color=Color.White)
        Text("آخر جلسات التدريب", color=Accent, fontSize=18.sp)
        if(history.isEmpty()) Text("لا توجد جلسات محفوظة بعد.", color=Color.LightGray)
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(history) { item ->
                val date=SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.getDefault()).format(Date(item.completedAt))
                Card(colors=CardDefaults.cardColors(containerColor=Panel)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(item.exerciseName, color=Color.White, fontWeight=FontWeight.Bold)
                        Text("${item.setsDone} مجموعات • $date", color=Color.LightGray, fontSize=12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(db:WorkoutDb, onBack:()->Unit) {
    var sound by remember { mutableStateOf(db.getSetting("sound","true")=="true") }
    var level by remember { mutableStateOf(db.getSetting("level","مبتدئ")) }
    var resetDialog by remember { mutableStateOf(false) }
    var restoreDialog by remember { mutableStateOf(false) }
    if(resetDialog) AlertDialog(onDismissRequest={resetDialog=false}, title={Text("إعادة تعيين التقدم؟")},
        text={Text("سيتم حذف سجل الإنجاز فقط.")},
        confirmButton={TextButton(onClick={db.resetProgress();resetDialog=false}){Text("تأكيد")}},
        dismissButton={TextButton(onClick={resetDialog=false}){Text("إلغاء")}})
    if(restoreDialog) AlertDialog(onDismissRequest={restoreDialog=false}, title={Text("استعادة الجدول الأصلي؟")},
        text={Text("سيتم حذف تعديلات المجموعات والتكرارات والراحة.")},
        confirmButton={TextButton(onClick={db.clearOverrides();restoreDialog=false}){Text("استعادة")}},
        dismissButton={TextButton(onClick={restoreDialog=false}){Text("إلغاء")}})
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement=Arrangement.spacedBy(13.dp)) {
        Header("الإعدادات", onBack)
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("صوت انتهاء المؤقت (إعداد محفوظ)", Modifier.weight(1f), color=Color.White)
            Switch(checked=sound,onCheckedChange={sound=it;db.saveSetting("sound",it.toString())})
        }
        Text("مستوى التدريب", color=Accent)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("مبتدئ","متوسط","متقدم").forEach { item ->
                FilterChip(selected=level==item,onClick={level=item;db.saveSetting("level",item)},label={Text(item)})
            }
        }
        Text("المستوى يحفظ كتفضيل؛ خفّض المجموعات والتكرارات يدوياً بما يناسب قدرتك.", color=Color.LightGray, fontSize=12.sp)
        OutlinedButton(onClick={resetDialog=true}) { Text("إعادة تعيين التقدم") }
        OutlinedButton(onClick={restoreDialog=true}) { Text("استعادة الجدول الافتراضي") }
        Text("لا يحتاج التطبيق إلى اتصال بالإنترنت ولا يطلب صلاحية الشبكة.", color=Color.LightGray)
        Text("الإصدار 1.2.0", color=Accent)
    }
}

@Composable
fun AnatomyScreen(exerciseId: String?, onBack:()->Unit) {
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Header("النموذج العضلي التفاعلي", onBack)
        Text("نموذج محلي مبسط للتوضيح، قابل للتدوير وإبراز مجموعات عضلية عامة.", color=Color.LightGray, fontSize=12.sp)
        AndroidView(modifier=Modifier.fillMaxSize(), factory={ context ->
            WebView(context).apply {
                settings.javaScriptEnabled=true
                settings.allowFileAccess=true
                settings.allowContentAccess=false
                webViewClient=WebViewClient()
                loadUrl("file:///android_asset/anatomy/index.html?exercise=${exerciseId ?: ""}")
            }
        })
    }
}
