import 'dart:async';

import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';

void main() {
  runApp(const StudyPlannerDashboardApp());
}

class StudyPlannerDashboardApp extends StatelessWidget {
  const StudyPlannerDashboardApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      debugShowCheckedModeBanner: false,
      title: 'Study Planner Dashboard',
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF2E6B4F)),
        useMaterial3: true,
      ),
      home: const DashboardPage(),
    );
  }
}

class DashboardStats {
  const DashboardStats({
    required this.total,
    required this.completed,
    required this.pending,
    required this.dueToday,
    required this.overdue,
  });

  final int total;
  final int completed;
  final int pending;
  final int dueToday;
  final int overdue;

  factory DashboardStats.fromMap(Map<dynamic, dynamic> map) {
    int read(String key) {
      final value = map[key];
      if (value is int) return value;
      return int.tryParse(value?.toString() ?? '') ?? 0;
    }

    return DashboardStats(
      total: read('total_tasks'),
      completed: read('completed_tasks'),
      pending: read('pending_tasks'),
      dueToday: read('due_today_tasks'),
      overdue: read('overdue_tasks'),
    );
  }

  static const empty = DashboardStats(
    total: 0,
    completed: 0,
    pending: 0,
    dueToday: 0,
    overdue: 0,
  );
}

class DashboardPage extends StatefulWidget {
  const DashboardPage({super.key});

  @override
  State<DashboardPage> createState() => _DashboardPageState();
}

class _DashboardPageState extends State<DashboardPage> with WidgetsBindingObserver {
  static const platform = MethodChannel('study_planner/stats');
  static const defaultSeconds = 25 * 60;

  DashboardStats stats = DashboardStats.empty;
  bool loadedFromAndroid = false;
  bool loading = true;

  Timer? timer;
  int remainingSeconds = defaultSeconds;
  bool running = false;
  int completedSessions = 0;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    platform.setMethodCallHandler(_handleMethodCall);
    _loadStats();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    platform.setMethodCallHandler(null);
    timer?.cancel();
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      _loadStats();
    }
  }

  Future<void> _handleMethodCall(MethodCall call) async {
    if (call.method == 'statsChanged') {
      await _loadStats();
    }
  }

  Future<void> _loadStats() async {
    try {
      final result = await platform.invokeMethod<Map<dynamic, dynamic>>('getStats');
      if (!mounted) return;
      setState(() {
        if (result != null) {
          stats = DashboardStats.fromMap(result);
          loadedFromAndroid = true;
        }
        loading = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        loading = false;
      });
    }
  }

  void _startOrPause() {
    if (running) {
      timer?.cancel();
      setState(() {
        running = false;
      });
      return;
    }

    timer = Timer.periodic(const Duration(seconds: 1), (ticker) {
      if (!mounted) return;
      if (remainingSeconds <= 1) {
        ticker.cancel();
        setState(() {
          remainingSeconds = 0;
          running = false;
          completedSessions += 1;
        });
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Focus session completed.')),
        );
        return;
      }
      setState(() {
        remainingSeconds -= 1;
      });
    });

    setState(() {
      running = true;
    });
  }

  void _resetTimer() {
    timer?.cancel();
    setState(() {
      running = false;
      remainingSeconds = defaultSeconds;
    });
  }

  String _formatTime(int totalSeconds) {
    final minutes = (totalSeconds ~/ 60).toString().padLeft(2, '0');
    final seconds = (totalSeconds % 60).toString().padLeft(2, '0');
    return '$minutes:$seconds';
  }

  @override
  Widget build(BuildContext context) {
    final progress = stats.total == 0 ? 0.0 : stats.completed / stats.total;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Study Dashboard'),
      ),
      body: loading
          ? const Center(child: CircularProgressIndicator())
          : ListView(
              padding: const EdgeInsets.all(16),
              children: [
                Text(
                  'Study Planner Dashboard',
                  style: Theme.of(context).textTheme.headlineSmall,
                ),
                const SizedBox(height: 8),
                Text(
                  loadedFromAndroid
                      ? 'Live summary from Study Planner Lite.'
                      : 'Open this dashboard from the Android app to load live task stats.',
                  style: Theme.of(context).textTheme.bodyMedium,
                ),
                const SizedBox(height: 16),
                Card(
                  child: Padding(
                    padding: const EdgeInsets.all(16),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'Progress Summary',
                          style: Theme.of(context).textTheme.titleLarge,
                        ),
                        const SizedBox(height: 12),
                        LinearProgressIndicator(value: progress),
                        const SizedBox(height: 8),
                        Text(
                          '${stats.completed} of ${stats.total} tasks completed (${(progress * 100).round()}%)',
                        ),
                        const SizedBox(height: 16),
                        Wrap(
                          spacing: 12,
                          runSpacing: 12,
                          children: [
                            _StatCard(label: 'Total', value: stats.total.toString()),
                            _StatCard(label: 'Completed', value: stats.completed.toString()),
                            _StatCard(label: 'Pending', value: stats.pending.toString()),
                            _StatCard(label: 'Due Today', value: stats.dueToday.toString()),
                            _StatCard(label: 'Overdue', value: stats.overdue.toString()),
                          ],
                        ),
                      ],
                    ),
                  ),
                ),
                const SizedBox(height: 16),
                Card(
                  child: Padding(
                    padding: const EdgeInsets.all(16),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'Pomodoro Timer',
                          style: Theme.of(context).textTheme.titleLarge,
                        ),
                        const SizedBox(height: 12),
                        Text(
                          _formatTime(remainingSeconds),
                          style: Theme.of(context).textTheme.displayMedium,
                        ),
                        const SizedBox(height: 8),
                        Text('Completed sessions: $completedSessions'),
                        const SizedBox(height: 12),
                        Row(
                          children: [
                            ElevatedButton(
                              onPressed: _startOrPause,
                              child: Text(running ? 'Pause' : 'Start'),
                            ),
                            const SizedBox(width: 12),
                            OutlinedButton(
                              onPressed: _resetTimer,
                              child: const Text('Reset'),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ),
              ],
            ),
    );
  }
}

class _StatCard extends StatelessWidget {
  const _StatCard({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: 140,
      child: Container(
        padding: const EdgeInsets.all(12),
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(12),
          color: Theme.of(context).colorScheme.surfaceContainerHighest,
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(value, style: Theme.of(context).textTheme.headlineSmall),
            const SizedBox(height: 4),
            Text(label),
          ],
        ),
      ),
    );
  }
}
