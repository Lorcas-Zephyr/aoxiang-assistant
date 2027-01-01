package cn.nwpu.campus;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ScheduleImport {
    private ScheduleImport() {}

    public static class RawSemester {
        public String name;
        public String dataSemester;
        public String startDate;
        public String endDate;

        public RawSemester(String name, String dataSemester) {
            this(name, dataSemester, null, null);
        }

        public RawSemester(String name, String dataSemester, String startDate, String endDate) {
            this.name = name;
            this.dataSemester = dataSemester;
            this.startDate = startDate;
            this.endDate = endDate;
        }
    }

    public static class RawCourse {
        public String name;
        public String code;
        public Double credits;
        public String teacher;
        public String assessmentMethod;
        public String scheduleText;
        public String location;
        public String dataSemester;
    }

    public static class ParsedData {
        public List<RawSemester> semesters = new ArrayList<>();
        public List<RawCourse> courses = new ArrayList<>();
        public String primaryDataSemester = "";
    }

    private static final Pattern CHINESE_SECTION_RANGE = Pattern.compile("第(十一|十二|十三|十四|十五|十六|十七|十八|十九|二十|一|二|三|四|五|六|七|八|九|十)节[~至\\-—]?第?(十一|十二|十三|十四|十五|十六|十七|十八|十九|二十|一|二|三|四|五|六|七|八|九|十)?节");
    private static final Pattern ARABIC_SECTION_RANGE_A = Pattern.compile("第(\\d+)[节~至\\-](?:第)?(\\d+)节");
    private static final Pattern ARABIC_SECTION_RANGE_B = Pattern.compile("(\\d+)[节~至\\-](\\d+)节");
    private static final Pattern ARABIC_SECTION_LIST = Pattern.compile("第((?:\\d+,)*\\d+)节");
    private static final Pattern ARABIC_SECTION_LIST_B = Pattern.compile("((?:\\d+,)*\\d+)节");
    private static final Pattern CHINESE_SECTION_SINGLE = Pattern.compile("第(十一|十二|十三|十四|十五|十六|十七|十八|十九|二十|一|二|三|四|五|六|七|八|九|十)节");
    private static final Pattern ARABIC_SECTION_SINGLE = Pattern.compile("第(\\d+)节");
    private static final Pattern ARABIC_SECTION_SINGLE_B = Pattern.compile("(\\d+)节");
    private static final Pattern WEEK_RANGE = Pattern.compile("(\\d{1,3})[~至\\-—](\\d{1,3})");
    private static final Pattern WEEK_SINGLE = Pattern.compile("(\\d{1,3})");
    private static final String[] ONLINE_KEYWORDS = {"网课", "线上", "在线"};
    private static final Map<String, Integer> CHINESE_NUMBERS = buildChineseNumbers();
    private static final Map<String, Integer> DAY_MAP = buildDayMap();

    public static ParsedData parsePayload(JSONObject payload) {
        ParsedData result = new ParsedData();
        result.primaryDataSemester = payload.optString("primarySemesterId", "").trim();
        JSONArray semesters = payload.optJSONArray("semesters");
        JSONArray courses = payload.optJSONArray("courses");
        if (semesters != null) {
            for (int i = 0; i < semesters.length(); i++) {
                JSONObject item = semesters.optJSONObject(i);
                if (item == null) continue;
                String name = item.optString("name");
                String value = item.optString("dataSemester", name);
                String startDate = item.isNull("startDate") ? null : item.optString("startDate", null);
                String endDate = item.isNull("endDate") ? null : item.optString("endDate", null);
                if (!name.isEmpty()) result.semesters.add(new RawSemester(name, value, startDate, endDate));
            }
        }
        if (courses != null) {
            for (int i = 0; i < courses.length(); i++) {
                JSONObject item = courses.optJSONObject(i);
                if (item == null) continue;
                RawCourse course = new RawCourse();
                course.name = item.optString("name");
                course.code = item.isNull("code") ? null : item.optString("code", null);
                course.credits = item.isNull("credits") ? null : item.optDouble("credits");
                course.teacher = item.isNull("teacher") ? null : item.optString("teacher", null);
                course.assessmentMethod = item.isNull("assessmentMethod") ? null : item.optString("assessmentMethod", null);
                course.scheduleText = item.optString("scheduleText");
                course.location = item.isNull("location") ? null : item.optString("location", null);
                course.dataSemester = item.optString("dataSemester");
                if (course.name != null && !course.name.trim().isEmpty()) result.courses.add(course);
            }
        }
        if (result.semesters.isEmpty()) {
            result.semesters.add(new RawSemester("当前学期", "current"));
        }
        return result;
    }

    public static List<ScheduleModels.Course> convertToCourses(List<RawCourse> rawCourses, String semesterId, String targetDataSemester) {
        Map<String, ScheduleModels.Course> grouped = new LinkedHashMap<>();
        int colorIndex = 0;
        for (RawCourse raw : rawCourses) {
            if (targetDataSemester != null && !targetDataSemester.isEmpty() && !targetDataSemester.equals(raw.dataSemester)) continue;
            if (raw.scheduleText == null || raw.scheduleText.trim().isEmpty()) continue;
            List<ScheduleModels.TimeSlot> timeSlots = parseScheduleText(raw.scheduleText);
            if (timeSlots.isEmpty()) continue;
            String teacher = mergeTeachers(raw.teacher);
            String location = emptyToNull(formatLocation(raw.location));
            for (ScheduleModels.TimeSlot slot : timeSlots) {
                slot.teacher = teacher;
                slot.location = location;
            }
            String code = emptyToNull(raw.code);
            String key = (code == null ? "" : code.toLowerCase(Locale.ROOT)) + "|" + raw.name.trim();
            ScheduleModels.Course existing = grouped.get(key);
            if (existing != null) {
                existing.timeSlots.addAll(timeSlots);
                existing.timeSlots = mergeContinuousSlots(existing.timeSlots);
                existing.location = mergeLocations(existing.location, location);
                existing.teacher = mergeTeachers(existing.teacher, teacher);
                continue;
            }
            ScheduleModels.Course course = new ScheduleModels.Course(UUID.randomUUID().toString(), raw.name.trim(), semesterId, timeSlots);
            course.source = "portal";
            course.code = emptyToNull(raw.code);
            course.credits = raw.credits;
            course.teacher = teacher;
            course.assessmentMethod = parseAssessment(raw.assessmentMethod);
            course.location = location;
            course.color = ScheduleModels.PRESET_COLORS.get(colorIndex % ScheduleModels.PRESET_COLORS.size());
            grouped.put(key, course);
            colorIndex++;
        }
        return new ArrayList<>(grouped.values());
    }

    static void updateTerm(ScheduleModels.Semester saved, RawSemester raw, List<ScheduleModels.Course> courses) {
        saved.dataSemester = raw.dataSemester;
        if (saved.customDates || raw.startDate == null || raw.startDate.isEmpty()) return;
        ScheduleModels.Semester term = createImportedSemester(raw, courses);
        saved.weekCount = term.weekCount;
        saved.startDate = term.startDate;
        saved.endDate = term.endDate;
    }

    static int findSemesterIndex(List<ScheduleModels.Semester> semesters, RawSemester raw) {
        if (semesters == null || raw == null) return -1;
        String rawId = raw.dataSemester == null ? "" : raw.dataSemester.trim();
        if (!rawId.isEmpty() && !"current".equals(rawId)) {
            for (int i = 0; i < semesters.size(); i++) {
                ScheduleModels.Semester s = semesters.get(i);
                if (s != null && s.dataSemester != null && rawId.equals(s.dataSemester.trim())) {
                    return i;
                }
            }
        }
        String rawName = raw.name == null ? "" : raw.name.trim();
        if (!rawName.isEmpty()) {
            for (int i = 0; i < semesters.size(); i++) {
                ScheduleModels.Semester s = semesters.get(i);
                if (s != null && s.name != null && rawName.equals(s.name.trim())) {
                    return i;
                }
            }
        }
        return -1;
    }

    static void sortSemesters(List<ScheduleModels.Semester> semesters) {
        if (semesters == null || semesters.size() <= 1) return;
        semesters.sort((a, b) -> {
            String sa = a == null || a.startDate == null ? "" : a.startDate.trim();
            String sb = b == null || b.startDate == null ? "" : b.startDate.trim();
            if (!sa.isEmpty() && !sb.isEmpty()) {
                int cmp = sb.compareTo(sa);
                if (cmp != 0) return cmp;
            } else if (!sa.isEmpty()) {
                return -1;
            } else if (!sb.isEmpty()) {
                return 1;
            }
            String na = a == null || a.name == null ? "" : a.name.trim();
            String nb = b == null || b.name == null ? "" : b.name.trim();
            return nb.compareTo(na);
        });
    }

    private static String identity(ScheduleModels.Course course) {
        String code = course.code == null ? "" : course.code.trim();
        return (code + "|" + course.name.trim()).toLowerCase(Locale.ROOT);
    }

    // A page scan can see just one table. Only a complete, non-empty response
    // can remove a previously synchronized course, never a user's own edits.
    static void mergeCourses(List<ScheduleModels.Course> courses, String semesterId,
                             List<ScheduleModels.Course> imported, boolean pageOnly) {
        if (imported.isEmpty()) return;
        Map<String, ScheduleModels.Course> next = new LinkedHashMap<>();
        for (ScheduleModels.Course course : imported) {
            course.semesterId = semesterId;
            course.source = "portal";
            next.put(identity(course), course);
        }
        List<ScheduleModels.Course> kept = new ArrayList<>();
        for (ScheduleModels.Course old : courses) {
            if (!semesterId.equals(old.semesterId)) {
                kept.add(old);
                continue;
            }
            String key = identity(old);
            ScheduleModels.Course replacement = next.get(key);
            boolean manual = "manual".equals(old.source) || (old.source.isEmpty() && old.id.startsWith("course-"));
            if (manual || (pageOnly && (replacement == null || replacement.timeSlots.size() < old.timeSlots.size()))) {
                kept.add(old);
                next.remove(key);
            } else if (replacement != null) {
                replacement.id = old.id;
                replacement.notes = old.notes;
                if (old.color != null) replacement.color = old.color;
                if (replacement.assessmentMethod == null) replacement.assessmentMethod = old.assessmentMethod;
            } else if (!"portal".equals(old.source)) {
                kept.add(old);
            }
        }
        courses.clear();
        courses.addAll(kept);
        courses.addAll(next.values());
    }

    public static ScheduleModels.Semester createImportedSemester(RawSemester raw, List<ScheduleModels.Course> courses) {
        int fallbackWeekCount = Math.max(17, calculateMaxWeek(courses));
        int year = LocalDate.now().getYear();
        int month = 9;
        if (raw.dataSemester != null) {
            Matcher matcher = Pattern.compile("(\\d{4})-(\\d{4})-(\\d+)").matcher(raw.dataSemester);
            if (matcher.find()) {
                year = Integer.parseInt(matcher.group(1));
                int term = Integer.parseInt(matcher.group(3));
                month = term == 2 ? 2 : 9;
                if (term == 2) year = Integer.parseInt(matcher.group(2));
            }
        }
        LocalDate start;
        try {
            start = raw.startDate == null || raw.startDate.trim().isEmpty()
                    ? ScheduleUtils.mondayOnOrBefore(LocalDate.of(year, month, month == 2 ? 24 : 1))
                    : ScheduleUtils.mondayOnOrBefore(LocalDate.parse(raw.startDate.trim()));
        } catch (Exception ignored) {
            start = ScheduleUtils.mondayOnOrBefore(LocalDate.of(year, month, month == 2 ? 24 : 1));
        }
        // 学期结束日期以教务下发的 endDate 为准（口径包含考试周，必然覆盖
        // 全部考试日期）；教务缺失时才退回按最后一门课推算。
        LocalDate end = null;
        try {
            end = raw.endDate == null || raw.endDate.trim().isEmpty()
                    ? null : LocalDate.parse(raw.endDate.trim());
        } catch (Exception ignored) {
            end = null;
        }
        if (end == null) {
            end = calculateLastCourseDate(start, courses);
            if (end == null) end = start.plusWeeks(fallbackWeekCount).minusDays(1);
        }
        // 教务口径异常偏短时保底，学期至少保留两周。
        LocalDate minimumEnd = start.plusWeeks(2).minusDays(1);
        if (end.isBefore(minimumEnd)) end = minimumEnd;
        int weekCount = ScheduleUtils.weekCountForRange(start, end);
        ScheduleModels.Semester semester = new ScheduleModels.Semester(
                "semester-" + UUID.randomUUID(),
                raw.name == null || raw.name.trim().isEmpty() ? "导入学期" : raw.name.trim(),
                start.toString(),
                end.toString(),
                weekCount,
                13,
                ScheduleModels.buildDefaultSectionTimes(13)
        );
        semester.dataSemester = raw.dataSemester;
        return semester;
    }

    public static List<ScheduleModels.TimeSlot> parseScheduleText(String value) {
        List<ScheduleModels.TimeSlot> slots = new ArrayList<>();
        if (value == null || value.trim().isEmpty()) {
            return slots;
        }
        String cleaned = value.replaceAll("<[^>]+>", " ").replace("&nbsp;", " ").replaceAll("\\s+", " ").trim();
        String[] segments = cleaned.split("[;；]");
        for (String rawSegment : segments) {
            String segment = rawSegment.trim();
            if (segment.isEmpty() || containsAny(segment, ONLINE_KEYWORDS)) continue;
            Integer day = parseDayOfWeek(segment);
            if (day == null) continue;
            int dayPosition = findDayPosition(segment);
            String weekPart = dayPosition >= 0 ? segment.substring(0, dayPosition) : segment;
            String restPart = dayPosition >= 0 ? segment.substring(dayPosition) : segment;
            List<Integer> sections = parseSections(restPart);
            if (sections.isEmpty()) continue;
            List<WeekRangeRule> weekRanges = extractWeekRangesWithRules(weekPart);
            for (WeekRangeRule weekRange : weekRanges) {
                slots.add(new ScheduleModels.TimeSlot(weekRange.range, weekRange.rule, day, sections));
            }
        }
        return mergeContinuousSlots(slots);
    }

    /**
     * Normalizes timetable rows without losing teacher/location differences.
     * The portal sometimes emits adjacent sections as separate rows even
     * though they are one continuous meeting. Such rows are merged only when
     * their day, repeat rule, metadata and effective week set match exactly.
     */
    public static List<ScheduleModels.TimeSlot> mergeContinuousSlots(List<ScheduleModels.TimeSlot> slots) {
        if (slots == null || slots.isEmpty()) return new ArrayList<>();
        Map<String, List<ScheduleModels.TimeSlot>> bySchedule = new LinkedHashMap<>();
        for (ScheduleModels.TimeSlot slot : slots) {
            if (slot == null || slot.classSections == null || slot.classSections.isEmpty()) continue;
            List<Integer> sections = new ArrayList<>(new HashSet<>(slot.classSections));
            Collections.sort(sections);
            slot.classSections = sections;
            String key = slot.dayOfWeek + ":" + slot.repeatRule.name()
                    + ":" + nullToEmpty(slot.teacher) + ":" + nullToEmpty(slot.location)
                    + ":" + effectiveWeekKey(slot);
            bySchedule.computeIfAbsent(key, unused -> new ArrayList<>()).add(slot);
        }
        List<ScheduleModels.TimeSlot> sectionMerged = new ArrayList<>();
        for (List<ScheduleModels.TimeSlot> group : bySchedule.values()) {
            group.sort(Comparator.comparingInt(slot -> Collections.min(slot.classSections)));
            for (ScheduleModels.TimeSlot slot : group) {
                if (sectionMerged.isEmpty()) {
                    sectionMerged.add(slot);
                    continue;
                }
                ScheduleModels.TimeSlot previous = sectionMerged.get(sectionMerged.size() - 1);
                if (sameSchedule(previous, slot)
                        && sectionsTouch(previous.classSections, slot.classSections)) {
                    Set<Integer> mergedSections = new HashSet<>(previous.classSections);
                    mergedSections.addAll(slot.classSections);
                    previous.classSections = new ArrayList<>(mergedSections);
                    Collections.sort(previous.classSections);
                } else {
                    sectionMerged.add(slot);
                }
            }
        }

        // Keep the existing behavior of coalescing adjacent week ranges after
        // section rows have been normalized.
        Map<String, List<ScheduleModels.TimeSlot>> grouped = new LinkedHashMap<>();
        for (ScheduleModels.TimeSlot slot : sectionMerged) {
            String key = slot.dayOfWeek + ":" + slot.classSections.toString() + ":" + slot.repeatRule.name()
                    + ":" + nullToEmpty(slot.teacher) + ":" + nullToEmpty(slot.location);
            grouped.computeIfAbsent(key, unused -> new ArrayList<>()).add(slot);
        }
        List<ScheduleModels.TimeSlot> merged = new ArrayList<>();
        for (List<ScheduleModels.TimeSlot> group : grouped.values()) {
            List<int[]> intervals = new ArrayList<>();
            for (ScheduleModels.TimeSlot slot : group) {
                List<Integer> weeks = ScheduleUtils.parseWeeks(slot.weekRange);
                if (weeks.isEmpty()) continue;
                intervals.add(new int[]{Collections.min(weeks), Collections.max(weeks)});
            }
            intervals.sort((a, b) -> Integer.compare(a[0], b[0]));
            List<int[]> mergedIntervals = new ArrayList<>();
            for (int[] interval : intervals) {
                if (mergedIntervals.isEmpty()) {
                    mergedIntervals.add(interval);
                    continue;
                }
                int[] last = mergedIntervals.get(mergedIntervals.size() - 1);
                if (interval[0] <= last[1] + 1) last[1] = Math.max(last[1], interval[1]);
                else mergedIntervals.add(interval);
            }
            for (int[] interval : mergedIntervals) {
                merged.add(new ScheduleModels.TimeSlot(
                        interval[0] == interval[1] ? String.valueOf(interval[0]) : interval[0] + "-" + interval[1],
                        group.get(0).repeatRule,
                        group.get(0).dayOfWeek,
                        group.get(0).classSections,
                        group.get(0).teacher,
                        group.get(0).location
                ));
            }
        }
        return merged;
    }

    private static boolean sameSchedule(ScheduleModels.TimeSlot first, ScheduleModels.TimeSlot second) {
        return first.dayOfWeek == second.dayOfWeek
                && first.repeatRule == second.repeatRule
                && nullToEmpty(first.teacher).equals(nullToEmpty(second.teacher))
                && nullToEmpty(first.location).equals(nullToEmpty(second.location))
                && effectiveWeekKey(first).equals(effectiveWeekKey(second));
    }

    private static boolean sectionsTouch(List<Integer> first, List<Integer> second) {
        int firstMin = Collections.min(first);
        int firstMax = Collections.max(first);
        int secondMin = Collections.min(second);
        int secondMax = Collections.max(second);
        return secondMin <= firstMax + 1 && firstMin <= secondMax + 1;
    }

    private static String effectiveWeekKey(ScheduleModels.TimeSlot slot) {
        List<Integer> weeks = ScheduleUtils.parseWeeks(slot.weekRange);
        Collections.sort(weeks);
        return weeks.toString();
    }

    private static List<Integer> parseSections(String text) {
        Matcher m = CHINESE_SECTION_RANGE.matcher(text);
        if (m.find()) return range(chineseNumber(m.group(1)), chineseNumber(m.group(2) == null ? m.group(1) : m.group(2)));
        m = ARABIC_SECTION_RANGE_A.matcher(text);
        if (m.find()) return range(parseInt(m.group(1)), parseInt(m.group(2)));
        m = ARABIC_SECTION_RANGE_B.matcher(text);
        if (m.find()) return range(parseInt(m.group(1)), parseInt(m.group(2)));
        m = ARABIC_SECTION_LIST.matcher(text);
        if (m.find()) return parseCsv(m.group(1));
        m = ARABIC_SECTION_LIST_B.matcher(text);
        if (m.find()) return parseCsv(m.group(1));
        m = CHINESE_SECTION_SINGLE.matcher(text);
        if (m.find()) return Arrays.asList(chineseNumber(m.group(1)));
        m = ARABIC_SECTION_SINGLE.matcher(text);
        if (m.find()) return Arrays.asList(parseInt(m.group(1)));
        m = ARABIC_SECTION_SINGLE_B.matcher(text);
        if (m.find()) return Arrays.asList(parseInt(m.group(1)));
        return new ArrayList<>();
    }

    private static ScheduleModels.RepeatRule parseRepeatRule(String text) {
        String normalized = text == null ? "" : text.replace('（', '(').replace('）', ')')
                .replaceAll("\\s+", "");
        if (normalized.contains("单周") || normalized.contains("(单)")) return ScheduleModels.RepeatRule.ODD;
        if (normalized.contains("双周") || normalized.contains("(双)")) return ScheduleModels.RepeatRule.EVEN;
        return ScheduleModels.RepeatRule.ALL;
    }

    private static List<WeekRangeRule> extractWeekRangesWithRules(String text) {
        // JWXT has returned several visually equivalent punctuation variants
        // across portal versions. Normalize them before applying the numeric
        // range patterns so the repeat marker is retained consistently.
        String converted = text == null ? "" : text
                .replace('～', '~')
                .replace('－', '-')
                .replace('–', '-')
                .replace('—', '-');
        for (Map.Entry<String, Integer> entry : CHINESE_NUMBERS.entrySet()) {
            converted = converted.replace("第" + entry.getKey() + "周", String.valueOf(entry.getValue()));
        }
        ScheduleModels.RepeatRule wholeRule = parseRepeatRule(converted);
        boolean hasOdd = wholeRule == ScheduleModels.RepeatRule.ODD;
        boolean hasEven = wholeRule == ScheduleModels.RepeatRule.EVEN;
        // When both markers occur in one expression, each comma-separated part owns its rule.
        String compact = converted.replace('（', '(').replace('）', ')').replaceAll("\\s+", "");
        hasOdd = compact.contains("单周") || compact.contains("(单)");
        hasEven = compact.contains("双周") || compact.contains("(双)");
        ScheduleModels.RepeatRule inheritedRule = hasOdd == hasEven ? ScheduleModels.RepeatRule.ALL : wholeRule;
        if (converted.isEmpty()) return Arrays.asList(new WeekRangeRule("1-17", ScheduleModels.RepeatRule.ALL));
        List<WeekRangeRule> ranges = new ArrayList<>();
        for (String raw : converted.split("[,，、]")) {
            String part = raw.trim();
            ScheduleModels.RepeatRule localRule = parseRepeatRule(part);
            if (localRule == ScheduleModels.RepeatRule.ALL) localRule = inheritedRule;
            part = part.replaceAll("[（(]\\s*[单双]\\s*[）)]", "")
                    .replace("单周", "").replace("双周", "").replace("周", "").trim();
            Matcher rangeMatcher = WEEK_RANGE.matcher(part);
            if (rangeMatcher.find()) {
                int start = parseInt(rangeMatcher.group(1));
                int end = parseInt(rangeMatcher.group(2));
                if (start > 0 && end >= start) {
                    ranges.add(new WeekRangeRule(start == end ? String.valueOf(start) : start + "-" + end, localRule));
                }
                continue;
            }
            Matcher singleMatcher = WEEK_SINGLE.matcher(part);
            if (singleMatcher.find()) {
                int week = parseInt(singleMatcher.group(1));
                if (week > 0) ranges.add(new WeekRangeRule(String.valueOf(week), localRule));
            }
        }
        return ranges.isEmpty()
                ? Arrays.asList(new WeekRangeRule("1-17", ScheduleModels.RepeatRule.ALL))
                : ranges;
    }

    private static final class WeekRangeRule {
        final String range;
        final ScheduleModels.RepeatRule rule;

        WeekRangeRule(String range, ScheduleModels.RepeatRule rule) {
            this.range = range;
            this.rule = rule;
        }
    }

    private static Integer parseDayOfWeek(String text) {
        for (Map.Entry<String, Integer> entry : DAY_MAP.entrySet()) {
            if (text.contains(entry.getKey())) return entry.getValue();
        }
        return null;
    }

    private static int findDayPosition(String text) {
        int index = -1;
        for (String key : DAY_MAP.keySet()) {
            int found = text.indexOf(key);
            if (found >= 0 && (index < 0 || found < index)) index = found;
        }
        return index;
    }

    private static int calculateMaxWeek(List<ScheduleModels.Course> courses) {
        int max = 0;
        for (ScheduleModels.Course course : courses) {
            for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                for (Integer week : ScheduleUtils.parseWeeks(slot.weekRange)) {
                    max = Math.max(max, week);
                }
            }
        }
        return max;
    }

    private static LocalDate calculateLastCourseDate(LocalDate semesterStart, List<ScheduleModels.Course> courses) {
        LocalDate last = null;
        for (ScheduleModels.Course course : courses) {
            for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                for (Integer week : ScheduleUtils.parseWeeks(slot.weekRange)) {
                    if (!ScheduleUtils.matchesRepeatRule(week, slot.repeatRule)) continue;
                    LocalDate date = ScheduleUtils.dateForWeekDay(semesterStart, week, slot.dayOfWeek);
                    if (last == null || date.isAfter(last)) last = date;
                }
            }
        }
        return last;
    }

    private static ScheduleModels.AssessmentMethod parseAssessment(String value) {
        if (value == null) return null;
        if (value.contains("考试")) return ScheduleModels.AssessmentMethod.EXAM;
        if (value.contains("考察")) return ScheduleModels.AssessmentMethod.INSPECTION;
        if (value.contains("PnP")) return ScheduleModels.AssessmentMethod.PNP;
        return null;
    }

    private static String mergeTeachers(String... values) {
        List<String> out = new ArrayList<>();
        for (String value : values) {
            if (value == null) continue;
            for (String name : value.split("[,，、;/；|｜\\s]+")) {
                String trimmed = name.trim();
                if (!trimmed.isEmpty() && !isTeacherMetadata(trimmed) && !out.contains(trimmed)) out.add(trimmed);
                if (out.size() == 15) break;
            }
            if (out.size() == 15) break;
        }
        return out.isEmpty() ? null : ScheduleUtils.join(out, "、");
    }

    private static boolean isTeacherMetadata(String value) {
        return value.matches(".*(?:学科基础|专业基础|专业核心|公共基础|通识教育|实践实训|集中实践|创新创业|素质拓展|全校|本科|研究生|培养方案|课程类别|必修|选修|限选|任选).*");
    }

    private static String mergeLocations(String... values) {
        List<String> out = new ArrayList<>();
        for (String value : values) {
            if (value == null) continue;
            for (String part : value.split("[\\n;；]+")) {
                String location = formatLocation(part);
                if (!location.isEmpty() && !out.contains(location)) out.add(location);
            }
        }
        return out.isEmpty() ? null : ScheduleUtils.join(out, "\n");
    }

    private static String formatLocation(String raw) {
        if (raw == null) return null;
        String cleaned = ScheduleModels.cleanLocationText(raw);
        return cleaned == null ? "" : cleaned;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean containsAny(String text, String[] keywords) {
        for (String keyword : keywords) if (text.contains(keyword)) return true;
        return false;
    }

    private static List<Integer> range(int start, int end) {
        List<Integer> out = new ArrayList<>();
        for (int value = Math.min(start, end); value <= Math.max(start, end); value++) out.add(value);
        return out;
    }

    private static List<Integer> parseCsv(String value) {
        List<Integer> out = new ArrayList<>();
        for (String part : value.split(",")) {
            int parsed = parseInt(part.trim());
            if (parsed > 0) out.add(parsed);
        }
        return out;
    }

    private static int chineseNumber(String value) {
        if (value == null) return 0;
        Integer parsed = CHINESE_NUMBERS.get(value);
        return parsed == null ? parseInt(value) : parsed;
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (Exception ignored) {
            return 0;
        }
    }

    private static String emptyToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static Map<String, Integer> buildChineseNumbers() {
        Map<String, Integer> map = new LinkedHashMap<>();
        map.put("一", 1); map.put("二", 2); map.put("三", 3); map.put("四", 4); map.put("五", 5);
        map.put("六", 6); map.put("七", 7); map.put("八", 8); map.put("九", 9); map.put("十", 10);
        map.put("十一", 11); map.put("十二", 12); map.put("十三", 13); map.put("十四", 14); map.put("十五", 15);
        map.put("十六", 16); map.put("十七", 17); map.put("十八", 18); map.put("十九", 19); map.put("二十", 20);
        map.put("二十一", 21); map.put("二十二", 22);
        return map;
    }

    private static Map<String, Integer> buildDayMap() {
        Map<String, Integer> map = new LinkedHashMap<>();
        map.put("周一", 1); map.put("周二", 2); map.put("周三", 3); map.put("周四", 4); map.put("周五", 5); map.put("周六", 6); map.put("周日", 7);
        map.put("星期一", 1); map.put("星期二", 2); map.put("星期三", 3); map.put("星期四", 4); map.put("星期五", 5); map.put("星期六", 6); map.put("星期日", 7); map.put("星期天", 7);
        return map;
    }
}
