import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:url_launcher/url_launcher.dart';

void main() => runApp(const MilitaryFreeApp());

const bg = Color(0xFF101812);
const panel = Color(0xFF1B2820);
const green = Color(0xFF9DBB69);
const gold = Color(0xFFD6B56D);

class MilitaryFreeApp extends StatelessWidget {
  const MilitaryFreeApp({super.key});

  @override
  Widget build(BuildContext context) => MaterialApp(
        debugShowCheckedModeBanner: false,
        title: 'التدريب العسكري',
        theme: ThemeData(
          useMaterial3: true,
          brightness: Brightness.dark,
          scaffoldBackgroundColor: bg,
          colorScheme: ColorScheme.fromSeed(
            seedColor: green,
            brightness: Brightness.dark,
          ),
          fontFamily: 'Outfit',
          appBarTheme: const AppBarTheme(
            backgroundColor: bg,
            foregroundColor: Colors.white,
          ),
        ),
        home: const RootPage(),
      );
}

class RootPage extends StatefulWidget {
  const RootPage({super.key});

  @override
  State<RootPage> createState() => _RootPageState();
}

class _RootPageState extends State<RootPage> {
  int tab = 0;
  bool loading = true;
  Map<String, dynamic> challenge = {};
  List<dynamic> days = [];
  Map<String, dynamic> exerciseData = {};
  Set<int> completed = {};
  Set<String> favorites = {};

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final raw =
        await rootBundle.loadString('assets/data/28day_military_challenge.json');
    final extra = await rootBundle.loadString('assets/data/CalistxDataiOS.json');
    challenge = jsonDecode(raw);
    days = challenge['days'];
    final videos = (jsonDecode(extra)['videos'] as List)
        .map((e) => Map<String, dynamic>.from(e as Map))
        .toList();
    for (final e in videos) {
      exerciseData[(e['title'] as String)
          .replaceFirst(RegExp(r'^E\d+\s*-\s*'), '')
          .toLowerCase()] = e;
    }
    final p = await SharedPreferences.getInstance();
    completed = (p.getStringList('completed') ?? []).map(int.parse).toSet();
    favorites = (p.getStringList('favorites') ?? []).toSet();
    if (mounted) setState(() => loading = false);
  }

  Future<void> toggleDay(int day) async {
    setState(() =>
        completed.contains(day) ? completed.remove(day) : completed.add(day));
    final p = await SharedPreferences.getInstance();
    await p.setStringList(
        'completed', completed.map((e) => e.toString()).toList());
  }

  Future<void> toggleFavorite(String id) async {
    setState(() =>
        favorites.contains(id) ? favorites.remove(id) : favorites.add(id));
    final p = await SharedPreferences.getInstance();
    await p.setStringList('favorites', favorites.toList());
  }

  @override
  Widget build(BuildContext context) {
    if (loading) {
      return const Scaffold(body: Center(child: CircularProgressIndicator()));
    }
    final pages = [
      HomeScreen(
        days: days,
        completed: completed,
        onOpen: (d) => _openDay(d),
        onAll: () => setState(() => tab = 1),
      ),
      DaysScreen(days: days, completed: completed, onOpen: _openDay),
      LibraryScreen(
        library: Map<String, dynamic>.from(challenge['exercise_library'] ?? {}),
        extra: exerciseData,
        favorites: favorites,
        onFavorite: toggleFavorite,
      ),
      SettingsScreen(completed: completed.length),
    ];
    return Directionality(
      textDirection: TextDirection.rtl,
      child: Scaffold(
        body: SafeArea(child: pages[tab]),
        bottomNavigationBar: NavigationBar(
          backgroundColor: panel,
          selectedIndex: tab,
          onDestinationSelected: (v) => setState(() => tab = v),
          destinations: const [
            NavigationDestination(
              icon: Icon(Icons.home_outlined),
              selectedIcon: Icon(Icons.home),
              label: 'الرئيسية',
            ),
            NavigationDestination(
              icon: Icon(Icons.calendar_month),
              label: 'التحدي',
            ),
            NavigationDestination(
              icon: Icon(Icons.fitness_center),
              label: 'التمارين',
            ),
            NavigationDestination(
              icon: Icon(Icons.settings_outlined),
              label: 'الإعدادات',
            ),
          ],
        ),
      ),
    );
  }

  void _openDay(Map<String, dynamic> day) {
    Navigator.push(
      context,
      MaterialPageRoute(
        builder: (_) => DayScreen(
          day: day,
          completed: completed.contains(day['day']),
          onComplete: () => toggleDay(day['day']),
          extra: exerciseData,
          favorites: favorites,
          onFavorite: toggleFavorite,
        ),
      ),
    );
  }
}

class HomeScreen extends StatelessWidget {
  final List<dynamic> days;
  final Set<int> completed;
  final void Function(Map<String, dynamic>) onOpen;
  final VoidCallback onAll;

  const HomeScreen({
    super.key,
    required this.days,
    required this.completed,
    required this.onOpen,
    required this.onAll,
  });

  @override
  Widget build(BuildContext context) {
    final next = days.firstWhere(
      (d) => !completed.contains(d['day']),
      orElse: () => days.last,
    );
    final pct = completed.length / 28;
    return ListView(
      padding: const EdgeInsets.all(18),
      children: [
        Row(
          children: [
            const Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'جاهز للمهمة؟',
                    style: TextStyle(fontSize: 27, fontWeight: FontWeight.w800),
                  ),
                  Text(
                    'ابنِ قوتك يومًا بعد يوم',
                    style: TextStyle(color: Colors.white60),
                  ),
                ],
              ),
            ),
            Image.asset(
              'assets/home/challenge_ic.png',
              width: 52,
              height: 52,
              errorBuilder: (_, __, ___) =>
                  const Icon(Icons.shield, size: 48, color: gold),
            ),
          ],
        ),
        const SizedBox(height: 22),
        Container(
          padding: const EdgeInsets.all(20),
          decoration: BoxDecoration(
            gradient: const LinearGradient(
              colors: [Color(0xFF344B35), Color(0xFF1B2B20)],
            ),
            borderRadius: BorderRadius.circular(22),
            border: Border.all(color: green.withOpacity(.35)),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text(
                'تحدي 28 يومًا',
                style: TextStyle(fontSize: 23, fontWeight: FontWeight.bold),
              ),
              const SizedBox(height: 6),
              const Text(
                'تدريبات وزن الجسم • المنزل',
                style: TextStyle(color: Colors.white70),
              ),
              const SizedBox(height: 20),
              Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Text('${completed.length} من 28 يومًا'),
                  Text('${(pct * 100).round()}%'),
                ],
              ),
              const SizedBox(height: 9),
              ClipRRect(
                borderRadius: BorderRadius.circular(20),
                child: LinearProgressIndicator(
                  value: pct,
                  minHeight: 9,
                  backgroundColor: Colors.white12,
                  color: green,
                ),
              ),
              const SizedBox(height: 18),
              SizedBox(
                width: double.infinity,
                child: FilledButton.icon(
                  onPressed: () => onOpen(Map<String, dynamic>.from(next)),
                  icon: const Icon(Icons.play_arrow),
                  label: Text(
                    completed.length == 28
                        ? 'مراجعة آخر يوم'
                        : 'ابدأ اليوم ${next['day']}',
                  ),
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 24),
        Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            const Text(
              'خطة التدريب',
              style: TextStyle(fontSize: 19, fontWeight: FontWeight.bold),
            ),
            TextButton(onPressed: onAll, child: const Text('عرض 28 يومًا')),
          ],
        ),
        GridView.builder(
          shrinkWrap: true,
          physics: const NeverScrollableScrollPhysics(),
          itemCount: 7,
          gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
            crossAxisCount: 7,
            crossAxisSpacing: 7,
            mainAxisSpacing: 7,
          ),
          itemBuilder: (c, i) {
            final done = completed.contains(i + 1);
            return Container(
              decoration: BoxDecoration(
                color: done ? green.withOpacity(.2) : panel,
                borderRadius: BorderRadius.circular(12),
                border: Border.all(color: done ? green : Colors.white10),
              ),
              child: Center(
                child: Text(
                  done ? '✓' : '${i + 1}',
                  style: TextStyle(
                    color: done ? green : Colors.white,
                    fontWeight: FontWeight.bold,
                  ),
                ),
              ),
            );
          },
        ),
        const SizedBox(height: 20),
        const InfoTile(
          icon: Icons.health_and_safety,
          title: 'تدرّب بذكاء',
          body: 'ابدأ بالإحماء، التزم بالراحة، وتوقف إذا شعرت بألم غير طبيعي.',
        ),
      ],
    );
  }
}

class DaysScreen extends StatelessWidget {
  final List<dynamic> days;
  final Set<int> completed;
  final void Function(Map<String, dynamic>) onOpen;

  const DaysScreen({
    super.key,
    required this.days,
    required this.completed,
    required this.onOpen,
  });

  @override
  Widget build(BuildContext context) => ListView(
        padding: const EdgeInsets.all(16),
        children: [
          const Text(
            'تحدي 28 يومًا',
            style: TextStyle(fontSize: 25, fontWeight: FontWeight.bold),
          ),
          const SizedBox(height: 5),
          const Text(
            'اختر أي يوم لعرض تفاصيل التدريب',
            style: TextStyle(color: Colors.white60),
          ),
          const SizedBox(height: 16),
          ...days.map((raw) {
            final d = Map<String, dynamic>.from(raw);
            final n = d['day'] as int;
            final done = completed.contains(n);
            return Card(
              color: panel,
              child: ListTile(
                onTap: () => onOpen(d),
                leading: CircleAvatar(
                  backgroundColor: done ? green : const Color(0xFF344638),
                  child: done
                      ? const Icon(Icons.check, color: bg)
                      : Text(
                          '$n',
                          style: const TextStyle(fontWeight: FontWeight.bold),
                        ),
                ),
                title: Text(
                  'اليوم $n — ${d['focus']}',
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(fontWeight: FontWeight.bold),
                ),
                subtitle: Text(
                  '${d['week_theme']} • ${d['environment'] == 'Home' ? 'المنزل' : d['environment']}',
                  style: const TextStyle(color: Colors.white54),
                ),
                trailing: const Icon(Icons.chevron_left),
              ),
            );
          }),
        ],
      );
}

class DayScreen extends StatelessWidget {
  final Map<String, dynamic> day;
  final bool completed;
  final VoidCallback onComplete;
  final Map<String, dynamic> extra;
  final Set<String> favorites;
  final Future<void> Function(String) onFavorite;

  const DayScreen({
    super.key,
    required this.day,
    required this.completed,
    required this.onComplete,
    required this.extra,
    required this.favorites,
    required this.onFavorite,
  });

  String ar(String s) => exerciseArabic[s] ?? s;

  @override
  Widget build(BuildContext context) {
    final ex = (day['exercises'] as List)
        .map((e) => Map<String, dynamic>.from(e as Map))
        .toList();
    final groups = <String, List<dynamic>>{};
    for (final e in ex) {
      groups.putIfAbsent(e['section'] ?? 'MAIN BLOCK', () => []).add(e);
    }
    return Directionality(
      textDirection: TextDirection.rtl,
      child: Scaffold(
        appBar: AppBar(title: Text('اليوم ${day['day']}')),
        body: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Text(
              day['focus'] ?? '',
              style: const TextStyle(fontSize: 24, fontWeight: FontWeight.bold),
            ),
            Text(
              'الأسبوع ${day['week']} • ${day['week_theme']}',
              style: const TextStyle(color: Colors.white60),
            ),
            const SizedBox(height: 18),
            ...groups.entries.map(
              (g) => Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Padding(
                    padding: const EdgeInsets.symmetric(vertical: 8),
                    child: Text(
                      sectionArabic[g.key] ?? g.key,
                      style: const TextStyle(
                        color: gold,
                        fontWeight: FontWeight.bold,
                        fontSize: 16,
                      ),
                    ),
                  ),
                  ...g.value.map((e) {
                    final id = e['exercise_id'].toString();
                    return Card(
                      color: panel,
                      child: ListTile(
                        onTap: () => Navigator.push(
                          context,
                          MaterialPageRoute(
                            builder: (_) => ExerciseScreen(
                              exercise: e,
                              extra: extra[id.toLowerCase()] ??
                                  extra[(e['name'] as String).toLowerCase()],
                              favorite: favorites.contains(id),
                              onFavorite: () => onFavorite(id),
                            ),
                          ),
                        ),
                        leading: const Icon(Icons.fitness_center, color: green),
                        title: Text(ar(e['name'] ?? '')),
                        subtitle: Text(
                          '${e['rounds'] ?? 1} ${e['rounds'] == 1 ? 'جولة' : 'جولات'} • ${categoryArabic[e['category']] ?? e['category'] ?? ''}',
                          style: const TextStyle(color: Colors.white54),
                        ),
                        trailing: const Icon(Icons.chevron_left),
                      ),
                    );
                  }),
                ],
              ),
            ),
            const SizedBox(height: 18),
            SizedBox(
              height: 52,
              child: FilledButton.icon(
                onPressed: onComplete,
                icon: Icon(completed ? Icons.check_circle : Icons.flag),
                label: Text(
                  completed ? 'تم إكمال هذا اليوم' : 'تحديد اليوم كمكتمل',
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class ExerciseScreen extends StatelessWidget {
  final Map<String, dynamic> exercise;
  final dynamic extra;
  final bool favorite;
  final VoidCallback onFavorite;

  const ExerciseScreen({
    super.key,
    required this.exercise,
    required this.extra,
    required this.favorite,
    required this.onFavorite,
  });

  String ar(String s) => exerciseArabic[s] ?? s;

  @override
  Widget build(BuildContext context) {
    final steps = (extra is Map ? extra['steps'] : null) as List? ?? [];
    final url =
        (exercise['url'] ?? (extra is Map ? extra['video_sd'] : null) ?? '')
            .toString();
    return Directionality(
      textDirection: TextDirection.rtl,
      child: Scaffold(
        appBar: AppBar(
          title: const Text('تفاصيل التمرين'),
          actions: [
            IconButton(
              onPressed: onFavorite,
              icon: Icon(
                favorite ? Icons.favorite : Icons.favorite_border,
                color: favorite ? Colors.redAccent : null,
              ),
            ),
          ],
        ),
        body: ListView(
          padding: const EdgeInsets.all(18),
          children: [
            Container(
              height: 150,
              decoration: BoxDecoration(
                color: panel,
                borderRadius: BorderRadius.circular(20),
              ),
              child: const Center(
                child: Icon(Icons.accessibility_new, size: 90, color: green),
              ),
            ),
            const SizedBox(height: 18),
            Text(
              ar(exercise['name'] ?? ''),
              style: const TextStyle(fontSize: 25, fontWeight: FontWeight.bold),
            ),
            const SizedBox(height: 8),
            Text(
              extra is Map
                  ? (extra['desc'] ?? '')
                  : 'نفّذ الحركة ببطء وتحكم، وحافظ على وضعية الجسم الصحيحة.',
              style: const TextStyle(color: Colors.white70, height: 1.6),
            ),
            const SizedBox(height: 20),
            const Text(
              'خطوات الأداء',
              style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold),
            ),
            const SizedBox(height: 8),
            if (steps.isEmpty)
              const Text(
                'حافظ على التنفس المنتظم ونفّذ التمرين بمدى حركة مريح.',
                style: TextStyle(color: Colors.white60),
              )
            else
              ...steps.asMap().entries.map(
                    (x) => Card(
                      color: panel,
                      child: ListTile(
                        leading: CircleAvatar(
                          backgroundColor: green.withOpacity(.2),
                          child: Text(
                            '${x.key + 1}',
                            style: const TextStyle(color: green),
                          ),
                        ),
                        title: Text(x.value['sub_title'] ?? ''),
                      ),
                    ),
                  ),
            if (url.isNotEmpty)
              Padding(
                padding: const EdgeInsets.only(top: 18),
                child: OutlinedButton.icon(
                  onPressed: () async {
                    final u = Uri.tryParse(url);
                    if (u != null) {
                      await launchUrl(u, mode: LaunchMode.externalApplication);
                    }
                  },
                  icon: const Icon(Icons.play_circle_outline),
                  label: const Text('مشاهدة شرح الفيديو (يتطلب الإنترنت)'),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

class LibraryScreen extends StatefulWidget {
  final Map<String, dynamic> library;
  final Map<String, dynamic> extra;
  final Set<String> favorites;
  final Future<void> Function(String) onFavorite;

  const LibraryScreen({
    super.key,
    required this.library,
    required this.extra,
    required this.favorites,
    required this.onFavorite,
  });

  @override
  State<LibraryScreen> createState() => _LibraryScreenState();
}

class _LibraryScreenState extends State<LibraryScreen> {
  String query = '';
  bool onlyFav = false;

  @override
  Widget build(BuildContext context) {
    final entries = (widget.library.entries.where((e) => e.key != 'ID'))
        .where((e) {
      final name = (e.value['name'] ?? '').toString();
      return (!onlyFav || widget.favorites.contains(e.key)) &&
          (name.toLowerCase().contains(query.toLowerCase()) ||
              e.key.toLowerCase().contains(query.toLowerCase()));
    }).toList();

    return Directionality(
      textDirection: TextDirection.rtl,
      child: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 18, 16, 8),
            child: Row(
              children: [
                const Expanded(
                  child: Text(
                    'مكتبة التمارين',
                    style: TextStyle(fontSize: 24, fontWeight: FontWeight.bold),
                  ),
                ),
                IconButton(
                  onPressed: () => setState(() => onlyFav = !onlyFav),
                  icon: Icon(
                    onlyFav ? Icons.favorite : Icons.favorite_border,
                    color: onlyFav ? Colors.redAccent : null,
                  ),
                ),
              ],
            ),
          ),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: TextField(
              onChanged: (v) => setState(() => query = v),
              decoration: InputDecoration(
                hintText: 'ابحث عن تمرين...',
                prefixIcon: const Icon(Icons.search),
                filled: true,
                fillColor: panel,
                border: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(15),
                  borderSide: BorderSide.none,
                ),
              ),
            ),
          ),
          Expanded(
            child: ListView.builder(
              padding: const EdgeInsets.all(12),
              itemCount: entries.length,
              itemBuilder: (c, i) {
                final e = entries[i];
                final name = e.value['name'].toString();
                final id = e.key;
                final isFav = widget.favorites.contains(id);
                return Card(
                  color: panel,
                  child: ListTile(
                    onTap: () => Navigator.push(
                      context,
                      MaterialPageRoute(
                        builder: (_) => ExerciseScreen(
                          exercise: {
                            'name': name,
                            'exercise_id': id,
                            'url': e.value['url'],
                          },
                          extra: widget.extra[name.toLowerCase()],
                          favorite: isFav,
                          onFavorite: () => widget.onFavorite(id),
                        ),
                      ),
                    ),
                    title: Text(exerciseArabic[name] ?? name),
                    subtitle: Text(
                      categoryArabic[e.value['category']] ??
                          e.value['category'] ??
                          '',
                      style: const TextStyle(color: Colors.white54),
                    ),
                    leading: const Icon(Icons.fitness_center, color: green),
                    trailing: IconButton(
                      onPressed: () => widget.onFavorite(id),
                      icon: Icon(
                        isFav ? Icons.favorite : Icons.favorite_border,
                        color: isFav ? Colors.redAccent : Colors.white54,
                      ),
                    ),
                  ),
                );
              },
            ),
          ),
        ],
      ),
    );
  }
}

class SettingsScreen extends StatelessWidget {
  final int completed;

  const SettingsScreen({super.key, required this.completed});

  @override
  Widget build(BuildContext context) => ListView(
        padding: const EdgeInsets.all(18),
        children: [
          const Text(
            'الإعدادات',
            style: TextStyle(fontSize: 25, fontWeight: FontWeight.bold),
          ),
          const SizedBox(height: 20),
          const InfoTile(
            icon: Icons.workspace_premium,
            title: 'كل الميزات مجانية',
            body: 'لا توجد اشتراكات أو مشتريات داخل التطبيق.',
          ),
          InfoTile(
            icon: Icons.emoji_events,
            title: 'إنجازك',
            body: 'أكملت $completed يومًا من أصل 28 يومًا.',
          ),
          const InfoTile(
            icon: Icons.wifi_off,
            title: 'العمل دون إنترنت',
            body:
                'الخطط والبيانات والصور المضمنة تعمل دون اتصال. تشغيل الفيديو يحتاج إلى الإنترنت.',
          ),
          const SizedBox(height: 12),
          const Text(
            'الإصدار 1.0.0',
            textAlign: TextAlign.center,
            style: TextStyle(color: Colors.white38),
          ),
        ],
      );
}

class InfoTile extends StatelessWidget {
  final IconData icon;
  final String title, body;

  const InfoTile({
    super.key,
    required this.icon,
    required this.title,
    required this.body,
  });

  @override
  Widget build(BuildContext context) => Card(
        color: panel,
        child: ListTile(
          leading: Icon(icon, color: gold),
          title:
              Text(title, style: const TextStyle(fontWeight: FontWeight.bold)),
          subtitle: Text(body, style: const TextStyle(color: Colors.white60)),
        ),
      );
}

const sectionArabic = {
  'WARM-UP': 'الإحماء',
  'MAIN BLOCK': 'التمارين الرئيسية',
  'COOL-DOWN': 'التهدئة والتمدد',
};

const categoryArabic = {
  'Mobility': 'مرونة وحركة',
  'Conditioning': 'لياقة وتحمل',
  'Upper Push': 'دفع الجزء العلوي',
  'Upper Pull': 'سحب الجزء العلوي',
  'Core': 'عضلات البطن والجذع',
  'Lower Body': 'الجزء السفلي',
  'Recovery': 'استشفاء وتمدد',
  'Legs': 'الساقان',
  'Full Body': 'الجسم كامل',
};

const exerciseArabic = {
  'Neck Rotations': 'تدوير الرقبة',
  'Neck Side Bends': 'إمالة الرقبة جانبًا',
  'Neck and Shoulder Roll': 'تدوير الرقبة والكتفين',
  'Shoulder Circles': 'دوائر الكتفين',
  'Wrist Circles': 'دوائر الرسغ',
  'Elbow Circles': 'دوائر المرفق',
  'Shoulder Circles (Arms Out)': 'دوائر الكتفين والذراعان ممدودتان',
  'Torso Bends': 'إمالة الجذع',
  'Hip Circles': 'دوائر الورك',
  'Knee Circles': 'دوائر الركبتين',
  'Ankle Circles': 'دوائر الكاحل',
  'Heel Raises': 'رفع الكعبين',
  'Standing Forward Bend': 'انحناء أمامي واقف',
  'High Knees Run': 'الجري مع رفع الركبتين',
  'Push-ups': 'تمرين الضغط',
  'Wide Push-ups': 'ضغط واسع',
  'Knee Push-ups': 'ضغط على الركبتين',
  'Tricep Dips (Chair)': 'غطس الترايسبس باستخدام كرسي',
  'Forearm Plank': 'بلانك على الساعدين',
  'Crunches': 'تمرين البطن (كرنش)',
  'Russian Twists': 'لف الجذع الروسي',
  'Back Extensions': 'تمديد الظهر',
  'Leg Raises from Forearm Plank': 'رفع الساق من وضع البلانك',
  'Downward Dog': 'وضعية الكلب المتجه للأسفل',
  'Cobra Stretch': 'تمدد الكوبرا',
  'Shoulder Stretch (Cross-arm)': 'تمدد الكتف عبر الصدر',
  'Triceps Stretch': 'تمدد العضلة ثلاثية الرؤوس',
  'Child\'s Pose': 'وضعية الطفل',
  'Jumping Jacks': 'القفز مع فتح وضم الذراعين والساقين',
  'Squats': 'القرفصاء',
  'Lunges': 'اندفاع أمامي',
  'Glute Bridge': 'جسر الأرداف',
  'Mountain Climbers': 'متسلق الجبل',
  'Burpees': 'تمرين بيربي',
  'Plank': 'بلانك',
  'Side Plank': 'بلانك جانبي',
  'Wall Sit': 'الجلوس على الحائط',
  'Calf Raises': 'رفع السمانة',
  'Superman': 'تمرين سوبرمان',
  'Bicycle Crunches': 'كرنش الدراجة',
  'Reverse Crunches': 'كرنش عكسي',
  'Leg Raises': 'رفع الساقين',
  'High Plank': 'بلانك مرتفع',
  'Incline Push-ups': 'ضغط مائل',
  'Decline Push-ups': 'ضغط مائل للأسفل',
  'Pike Push-ups': 'ضغط بايك',
  'Diamond Push-ups': 'ضغط الماسة',
  'Pull-ups': 'عقلة',
  'Chin-ups': 'عقلة قبضة عكسية',
  'Inverted Rows': 'سحب أفقي',
  'Dips': 'غطس متوازي',
  'Step-ups': 'صعود الدرجة',
  'Bulgarian Split Squats': 'قرفصاء بلغارية',
  'Hip Thrusts': 'دفع الورك',
  'Donkey Kicks': 'ركلات الحمار',
  'Fire Hydrants': 'فتح الورك الجانبي',
  'Bird Dog': 'تمرين الطائر والكلب',
  'Dead Bug': 'تمرين الحشرة الميتة',
  'Flutter Kicks': 'رفرفة الساقين',
  'Scissor Kicks': 'ركلات المقص',
  'Toe Touches': 'لمس أصابع القدم',
  'Arm Circles': 'دوائر الذراعين',
  'Jump Squats': 'قرفصاء مع قفز',
  'Tuck Jumps': 'قفز مع ضم الركبتين',
  'Skater Jumps': 'قفز المتزلج',
  'Broad Jumps': 'قفز طويل',
  'Plank Jacks': 'بلانك مع فتح وضم الساقين',
  'Bear Crawl': 'مشي الدب',
  'Inchworms': 'تمرين الدودة',
  'Running in Place': 'الجري في المكان',
  'Butt Kicks': 'ركل الكعبين للخلف',
  'Side Lunges': 'اندفاع جانبي',
  'Reverse Lunges': 'اندفاع خلفي',
  'Wall Push-ups': 'ضغط على الحائط',
  'Knee Plank': 'بلانك على الركبتين',
  'Seated Forward Bend': 'انحناء أمامي جالس',
  'Cat Cow': 'تمدد القطة والبقرة',
  'Sphinx Stretch': 'تمدد أبو الهول',
  'Quad Stretch': 'تمدد الفخذ الأمامي',
  'Hamstring Stretch': 'تمدد العضلة الخلفية للفخذ',
  'Calf Stretch': 'تمدد السمانة',
  'Chest Stretch': 'تمدد الصدر',
  'Neck Stretch': 'تمدد الرقبة',
  'Hip Flexor Stretch': 'تمدد مثنيات الورك',
};