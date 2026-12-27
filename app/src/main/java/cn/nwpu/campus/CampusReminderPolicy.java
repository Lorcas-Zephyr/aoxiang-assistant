package cn.nwpu.campus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 课程上课、考试、校车发车实时更新（Live Updates）提醒的纯判定逻辑。
 * 不依赖 Android Framework，便于直接进行单元测试。
 */
final class CampusReminderPolicy {
    static final String KIND_COURSE = "course";
    static final String KIND_EXAM = "exam";
    static final String KIND_BUS = "bus";

    static final int DEFAULT_COURSE_LEAD_MINUTES = 15;
    static final int DEFAULT_EXAM_LEAD_MINUTES = 30;
    static final int DEFAULT_BUS_LEAD_MINUTES = 30;

    /** 结束后在岛上继续保留 5 分钟再自动收起。 */
    static final long POST_END_GRACE_MS = 5L * 60_000L;
    /** 向前扫描未来几天内的课程与考试安排。 */
    static final int LOOKAHEAD_DAYS = 7;

    private CampusReminderPolicy() {}

    static final class ReminderEvent {
        final String key;
        final String kind;
        final String title;
        final String startTimeText;
        final String location;
        final long startAtMillis;
        final long endAtMillis;
        final long leadMillis;
        final int targetTab;

        ReminderEvent(String key, String kind, String title, String startTimeText, String location,
                      long startAtMillis, long endAtMillis, long leadMillis, int targetTab) {
            this.key = key;
            this.kind = kind;
            this.title = title == null ? "" : title.trim();
            this.startTimeText = startTimeText == null ? "" : startTimeText.trim();
            this.location = compactLocation(location);
            this.startAtMillis = startAtMillis;
            this.endAtMillis = Math.max(startAtMillis, endAtMillis);
            this.leadMillis = Math.max(60_000L, leadMillis);
            this.targetTab = targetTab;
        }

        long windowStartMillis() {
            return startAtMillis - leadMillis;
        }

        long windowEndMillis() {
            return endAtMillis + POST_END_GRACE_MS;
        }

        boolean isActive(long now) {
            return now >= windowStartMillis() && now < windowEndMillis();
        }
    }

    static List<ReminderEvent> collectUpcoming(
            List<ScheduleModels.Semester> semesters,
            String selectedSemesterId,
            List<ScheduleModels.Course> courses,
            List<ScheduleModels.Exam> exams,
            BusModels.Snapshot busSnapshot,
            boolean courseEnabled,
            int courseLeadMinutes,
            boolean examEnabled,
            int examLeadMinutes,
            boolean busEnabled,
            int busLeadMinutes,
            long now,
            ZoneId zone) {
        List<ReminderEvent> events = new ArrayList<>();
        LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();

        if (courseEnabled && courses != null && !courses.isEmpty() && semesters != null && !semesters.isEmpty()) {
            long leadMs = Math.max(1, courseLeadMinutes) * 60_000L;
            for (int offset = 0; offset <= LOOKAHEAD_DAYS; offset++) {
                LocalDate date = today.plusDays(offset);
                ScheduleModels.Semester semester = resolveSemesterForDate(semesters, selectedSemesterId, date);
                if (semester == null) continue;
                int week = ScheduleUtils.weekNumberForDate(date, semester);
                if (week < 1) continue;
                int dow = date.getDayOfWeek().getValue();
                for (ScheduleModels.Course course : courses) {
                    if (course == null) continue;
                    if (course.semesterId != null && !course.semesterId.isEmpty()
                            && !course.semesterId.equals(semester.id)) continue;
                    List<ScheduleModels.TimeSlot> meetings = ScheduleUtils.meetingsForWeekDay(course, week, dow);
                    for (ScheduleModels.TimeSlot slot : meetings) {
                        if (slot.classSections == null || slot.classSections.isEmpty()) continue;
                        int first = Collections.min(slot.classSections);
                        int last = Collections.max(slot.classSections);
                        String loc = firstNonEmpty(slot.location, course.location);
                        ScheduleModels.SectionTime st = ScheduleModels.sectionTimeFor(semester, loc, date, first);
                        ScheduleModels.SectionTime et = ScheduleModels.sectionTimeFor(semester, loc, date, last);
                        if (st == null || st.start == null || st.start.isEmpty()) continue;
                        long startMs = toEpochMillis(date, st.start, zone);
                        if (startMs < 0L) continue;
                        long endMs = et != null && et.end != null && !et.end.isEmpty()
                                ? toEpochMillis(date, et.end, zone) : startMs + 45 * 60_000L;
                        if (endMs < startMs) endMs = startMs + 45 * 60_000L;
                        if (endMs + POST_END_GRACE_MS <= now) continue;
                        String name = firstNonEmpty(course.name, "课程");
                        String key = KIND_COURSE + ":" + firstNonEmpty(course.id, name) + ":" + date + ":" + first;
                        events.add(new ReminderEvent(key, KIND_COURSE, name, normalizeClock(st.start), loc,
                                startMs, endMs, leadMs, 1));
                    }
                }
            }
        }

        if (examEnabled && exams != null && !exams.isEmpty()) {
            long leadMs = Math.max(1, examLeadMinutes) * 60_000L;
            LocalDate maxDate = today.plusDays(LOOKAHEAD_DAYS);
            for (ScheduleModels.Exam exam : exams) {
                if (exam == null || exam.date == null || exam.date.isEmpty()
                        || exam.startTime == null || exam.startTime.isEmpty()) continue;
                LocalDate examDate = parseDate(exam.date);
                if (examDate == null || examDate.isBefore(today) || examDate.isAfter(maxDate)) continue;
                long startMs = toEpochMillis(examDate, exam.startTime, zone);
                if (startMs < 0L) continue;
                long endMs = exam.endTime != null && !exam.endTime.isEmpty()
                        ? toEpochMillis(examDate, exam.endTime, zone) : startMs + 120 * 60_000L;
                if (endMs < startMs) endMs = startMs + 120 * 60_000L;
                if (endMs + POST_END_GRACE_MS <= now) continue;
                String name = firstNonEmpty(exam.name, "考试");
                String key = KIND_EXAM + ":" + name + ":" + exam.date + ":" + exam.startTime;
                events.add(new ReminderEvent(key, KIND_EXAM, name, normalizeClock(exam.startTime), exam.location,
                        startMs, endMs, leadMs, 1));
            }
        }

        if (busEnabled && busSnapshot != null && busSnapshot.reservations != null) {
            long leadMs = Math.max(1, busLeadMinutes) * 60_000L;
            for (BusModels.Reservation reservation : busSnapshot.reservations) {
                if (reservation == null || reservation.rejected()) continue;
                LocalDateTime departure = reservation.departureAt();
                if (departure == null) continue;
                long startMs = departure.atZone(zone).toInstant().toEpochMilli();
                if (startMs + POST_END_GRACE_MS <= now) continue;
                String departClock = normalizeClock(reservation.departTime);
                String key = BusReminderPolicy.departureKey(reservation);
                events.add(new ReminderEvent(key, KIND_BUS, "即将发车", departClock, "",
                        startMs, startMs, leadMs, 6));
            }
        }

        events.sort(Comparator.comparingLong(e -> e.startAtMillis));
        return events;
    }

    /**
     * 精简教室类地点：例如「长安校区 教学西楼C座 教西C3-103」只保留末尾教室「教西C3-103」。
     */
    static String compactLocation(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return "";
        String[] lines = trimmed.split("[\\r\\n]+");
        String lastLine = "";
        for (int i = lines.length - 1; i >= 0; i--) {
            String candidate = lines[i].trim();
            if (!candidate.isEmpty()) {
                lastLine = candidate;
                break;
            }
        }
        if (lastLine.isEmpty()) return "";
        String[] tokens = lastLine.split("\\s+");
        if (tokens.length <= 1) return lastLine;
        String last = tokens[tokens.length - 1];
        if (containsCjk(last)) {
            return last;
        }
        String prev = tokens[tokens.length - 2];
        if (!prev.endsWith("校区")) {
            return prev + last;
        }
        return last;
    }

    /**
     * 岛左侧文本：
     * - 课程：上课时间（如 14:00）
     * - 考试：考试时间（如 14:00）
     * - 校车：即将发车
     */
    static String islandLeftText(ReminderEvent event) {
        if (event == null) return "";
        if (KIND_BUS.equals(event.kind)) return "即将发车";
        return event.startTimeText;
    }

    /**
     * 岛右侧文本：
     * - 课程：精简教室地点（如 教西C3-103）
     * - 考试：精简考场地点（如 教西D100）
     * - 校车：发车时间（如 12:25）
     */
    static String islandRightText(ReminderEvent event) {
        if (event == null) return "";
        if (KIND_BUS.equals(event.kind)) return event.startTimeText;
        return event.location;
    }

    /**
     * AOSP Android 16 单胶囊短文本（当系统仅渲染左侧图标 + 右侧短文本时使用，不带斜杠）：
     * - 课程：14:00 教西C3-103
     * - 考试：14:00 教西D100
     * - 校车：即将发车 12:25
     */
    static String shortChipText(ReminderEvent event) {
        if (event == null) return "";
        return joinNonEmpty(" ", islandLeftText(event), islandRightText(event));
    }

    /**
     * 通知展开标题：
     * - 课程：课程名称
     * - 考试：考试课程名称
     * - 校车：即将发车
     */
    static String expandedTitle(ReminderEvent event) {
        if (event == null) return "";
        if (KIND_BUS.equals(event.kind)) return "即将发车";
        return event.title;
    }

    /**
     * 通知展开正文（无进度条与倒计时，仅显示开始时间与精简地点）：
     * - 课程：上课时间 14:00 · 教西C3-103
     * - 考试：考试时间 14:00 · 教西D100
     * - 校车：发车时间 12:25
     */
    static String expandedText(ReminderEvent event) {
        if (event == null) return "";
        if (KIND_BUS.equals(event.kind)) {
            return event.startTimeText.isEmpty() ? "即将发车" : "发车时间 " + event.startTimeText;
        }
        String timePrefix = KIND_EXAM.equals(event.kind) ? "考试时间 " : "上课时间 ";
        String timePart = event.startTimeText.isEmpty() ? "" : timePrefix + event.startTimeText;
        return joinNonEmpty(" · ", timePart, event.location);
    }

    /**
     * 计算下一次闹钟唤醒时刻（毫秒时间戳）：
     * - 活跃事件：在结束后 5 分钟（windowEndMillis）触发收起
     * - 未来事件：在提醒窗口起点（windowStartMillis）触发推送
     */
    static long nextAlarmAt(List<ReminderEvent> events, long now) {
        if (events == null || events.isEmpty()) return -1L;
        long next = Long.MAX_VALUE;
        for (ReminderEvent event : events) {
            if (event.isActive(now)) {
                long end = event.windowEndMillis();
                if (end < next) next = end;
            } else if (event.windowStartMillis() > now) {
                long start = event.windowStartMillis();
                if (start < next) next = start;
            }
        }
        return next == Long.MAX_VALUE ? -1L : next;
    }

    private static boolean containsCjk(String value) {
        if (value == null) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= '\u4E00' && c <= '\u9FFF') return true;
        }
        return false;
    }

    private static ScheduleModels.Semester resolveSemesterForDate(
            List<ScheduleModels.Semester> semesters, String selectedId, LocalDate date) {
        String dateKey = date.toString();
        for (ScheduleModels.Semester s : semesters) {
            if (s != null && s.startDate != null && s.endDate != null
                    && !s.startDate.isEmpty() && !s.endDate.isEmpty()
                    && dateKey.compareTo(s.startDate) >= 0
                    && dateKey.compareTo(s.endDate) <= 0) {
                return s;
            }
        }
        if (selectedId != null && !selectedId.isEmpty()) {
            for (ScheduleModels.Semester s : semesters) {
                if (s != null && selectedId.equals(s.id)) return s;
            }
        }
        return semesters.get(0);
    }

    private static LocalDate parseDate(String raw) {
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String normalizeClock(String raw) {
        if (raw == null) return "";
        String clean = raw.trim();
        if (clean.length() == 4 && clean.charAt(1) == ':') clean = "0" + clean;
        return clean.length() >= 5 ? clean.substring(0, 5) : clean;
    }

    private static long toEpochMillis(LocalDate date, String hhmm, ZoneId zone) {
        try {
            String clean = normalizeClock(hhmm);
            LocalTime time = LocalTime.parse(clean);
            return LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli();
        } catch (Exception ignored) {
            return -1L;
        }
    }

    private static String firstNonEmpty(String a, String b) {
        if (a != null && !a.trim().isEmpty()) return a.trim();
        if (b != null && !b.trim().isEmpty()) return b.trim();
        return "";
    }

    private static String joinNonEmpty(String sep, String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null) continue;
            String t = p.trim();
            if (t.isEmpty()) continue;
            if (sb.length() > 0) sb.append(sep);
            sb.append(t);
        }
        return sb.toString();
    }
}
