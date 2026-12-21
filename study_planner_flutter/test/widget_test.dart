import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';

import 'package:study_planner_flutter/main.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  const MethodChannel statsChannel = MethodChannel('study_planner/stats');

  setUp(() {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(statsChannel, (MethodCall call) async {
      if (call.method == 'getStats') {
        return <String, int>{
          'total_tasks': 5,
          'completed_tasks': 3,
          'pending_tasks': 2,
          'due_today_tasks': 1,
          'overdue_tasks': 1,
        };
      }
      return null;
    });
  });

  tearDown(() {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(statsChannel, null);
  });

  testWidgets('dashboard renders', (WidgetTester tester) async {
    await tester.pumpWidget(const StudyPlannerDashboardApp());
    await tester.pumpAndSettle();

    expect(find.text('Study Dashboard'), findsOneWidget);
    expect(find.text('Study Planner Dashboard'), findsOneWidget);
    expect(find.text('3 of 5 tasks completed (60%)'), findsOneWidget);
    expect(find.text('Pomodoro Timer'), findsOneWidget);
  });
}
