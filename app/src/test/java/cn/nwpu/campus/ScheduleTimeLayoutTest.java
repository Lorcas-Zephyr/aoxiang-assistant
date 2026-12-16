package cn.nwpu.campus;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;

public class ScheduleTimeLayoutTest {
    @Test
    public void updateRetainsCustomSectionTimesAcrossSemesterReload() {
        ScheduleModels.Semester saved = new ScheduleModels.Semester("s", "学期", "2026-08-31", "2026-12-27", 17, 2,
                Arrays.asList(new ScheduleModels.SectionTime("08:17", "09:02"),
                        new ScheduleModels.SectionTime("09:12", "09:57")));
        saved.customDates = true;
        ScheduleModels.Semester restored = ScheduleModels.Semester.from(saved.json());
        assertEquals("08:17", restored.sectionTimes.get(0).start);
        assertEquals("09:12", restored.sectionTimes.get(1).start);
    }

    @Test
    public void mapsMidSectionTimesProportionally() {
        ScheduleModels.Semester semester = new ScheduleModels.Semester(
                "s", "测试学期", "2026-08-31", "2026-12-31", 17, 2,
                Arrays.asList(new ScheduleModels.SectionTime("08:30", "09:15"),
                        new ScheduleModels.SectionTime("09:25", "10:10")));

        assertEquals(29.333f, ScheduleTimeLayout.offsetPx(semester,
                LocalDate.parse("2026-09-01"), null, LocalTime.parse("08:52"), 60f), 0.01f);
        assertEquals(60f, ScheduleTimeLayout.offsetPx(semester,
                LocalDate.parse("2026-09-01"), null, LocalTime.parse("09:20"), 60f), 0.01f);
        assertEquals(100f, ScheduleTimeLayout.offsetPx(semester,
                LocalDate.parse("2026-09-01"), null, LocalTime.parse("09:55"), 60f), 0.01f);
    }
}
