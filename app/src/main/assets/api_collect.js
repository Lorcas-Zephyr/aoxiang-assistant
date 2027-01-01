(function (mode) {
  const allowNavigation = __ALLOW_NAV__;
  // 校车系统用 localStorage.NO 作为身份参数，首次进入时由原生层注入。
  const BUS_NO = __BUS_NO__;
  // The long-lived NWPU App session is shared by every first-party API call.
  // It is only attached to NWPU hosts; third-party resources never receive it.
  const SHARED_TOKEN = __AXXT_TOKEN__;
  const host = location.hostname;
  const path = location.pathname;
  const stateKey = "__aoxiangAssistantApiState_" + mode;

  const result = (phase, extra) => JSON.stringify(Object.assign({ phase }, extra || {}));
  const state = () => window[stateKey];
  const setState = (value) => {
    window[stateKey] = value;
    return value;
  };

  // 账号锁定保护：锁定后不再驱动接口采集。
  // “账号被锁定怎么办”“如何解锁”这类帮助文案要排除，
  // 不能因为帮助链接就停掉采集。
  const lockPattern = /用户账号锁定|(?:账号|账户)(?:已被|已)锁定|(?:您的|该)(?:账号|账户)被锁定|account has been locked|too many failed login attempts/i;
  const lockHelpPattern = /(?:锁定|被锁)[^。\n]{0,8}(?:[?？]|怎么|如何|办|原因|帮助|说明)|如何解锁|怎么解锁|解锁(?:方法|流程|方式|说明)/;
  const isLockText = (value) => {
    const compact = String(value == null ? "" : value).replace(/\s+/g, " ").trim();
    return !!compact && lockPattern.test(compact) && !lockHelpPattern.test(compact);
  };
  const pageText = (() => {
    try {
      return String(document.body ? document.body.innerText : "");
    } catch (ignored) {
      return "";
    }
  })();
  const ACCOUNT_LOCKED_PHASE = "account_locked";
  const accountLockedResult = () => result(ACCOUNT_LOCKED_PHASE, {
    message: "账号已被锁定，请先完成统一认证解锁后再采集"
  });
  const accountLockedError = () => {
    const error = new Error("账号已被锁定");
    error.accountLocked = true;
    return error;
  };

  const FETCH_TIMEOUT_MS = 12000;

  // 页面已经明确提示锁定时，先停采集，不要再跳转或请求接口；
  // 继续跳转只会收到更多锁定响应，也会增加失败登录次数。
  if (isLockText(pageText)) {
    return accountLockedResult();
  }

  const fetchResponse = async (url, options) => {
    const opts = options || {};
    const timeoutMs = Number(opts.timeoutMs) > 0 ? Number(opts.timeoutMs) : FETCH_TIMEOUT_MS;
    const controller = typeof AbortController === "function" ? new AbortController() : null;
    const timer = controller ? setTimeout(() => controller.abort(), timeoutMs) : null;
    try {
      const omitSharedToken = !!opts.omitSharedToken;
      const request = Object.assign({}, opts, {
        credentials: "include",
        cache: "no-store",
        signal: controller ? controller.signal : undefined
      });
      delete request.omitSharedToken;
      delete request.timeoutMs;
      const target = new URL(url, location.href);
      if (!omitSharedToken && SHARED_TOKEN && /(?:^|\.)nwpu\.edu\.cn$/i.test(target.hostname)) {
        request.headers = Object.assign({}, request.headers || {}, {
          "x-cas-token": SHARED_TOKEN
        });
      }
      return await fetch(target.href, request);
    } finally {
      if (timer) clearTimeout(timer);
    }
  };

  const fetchText = async (url, options) => {
    const response = await fetchResponse(url, options);
    const content = await response.text();
    if (isLockText(content)) throw accountLockedError();
    if (!response.ok) throw new Error("HTTP " + response.status + " " + url);
    return content;
  };

  const fetchJson = async (url, options) => {
    const opts = Object.assign({}, options || {});
    opts.headers = Object.assign({ Accept: "application/json" }, opts.headers || {});
    const response = await fetchResponse(url, opts);
    const content = await response.text();
    if (isLockText(content)) throw accountLockedError();
    if (!response.ok) throw new Error("HTTP " + response.status + " " + url);
    return JSON.parse(content);
  };

  const decodeJavascriptString = (value) => {
    const normalized = String(value || "").replace(/\\'/g, "'");
    return JSON.parse('"' + normalized + '"');
  };

  const extractSemesters = (html) => {
    const match = String(html || "").match(
      /(?:var|const|let)\s+semesters\s*=\s*JSON\.parse\(\s*'([\s\S]*?)'\s*\)/);
    if (!match) throw new Error("Semester data unavailable");
    const semesters = JSON.parse(decodeJavascriptString(match[1]));
    if (!Array.isArray(semesters) || !semesters.length) {
      throw new Error("No semester data");
    }
    return semesters;
  };

  const extractStudentId = (html) => {
    const source = String(html || "");
    const hidden = source.match(/id=["']studentId["'][^>]*value=["']([^"']+)["']/i) ||
      source.match(/value=["']([^"']+)["'][^>]*id=["']studentId["']/i);
    if (hidden && hidden[1]) return hidden[1];
    const variable = source.match(/(?:var|const|let)\s+studentId\s*=\s*["']?([^;"'\s]+)["']?\s*;/);
    return variable && variable[1] ? variable[1] : "";
  };

  const studentIdFromScheduleResources = () => {
    try {
      for (const entry of performance.getEntriesByType("resource").slice().reverse()) {
        const match = String(entry && entry.name || "").match(
          /\/for-std\/course-table\/semester\/[^/]+\/print-data\/([^/?#]+)/);
        if (match && match[1]) return decodeURIComponent(match[1]);
      }
    } catch (ignored) {}
    return "";
  };

  const studentIdFromCurrentPage = () => {
    const input = document.querySelector("#studentId");
    return String(window.studentId || input && input.value || "");
  };

  const waitForScheduleStudentId = () => new Promise((resolve) => {
    const deadline = Date.now() + 4000;
    const check = () => {
      const value = studentIdFromScheduleResources() || studentIdFromCurrentPage();
      if (value || Date.now() >= deadline) {
        resolve(value);
      } else {
        setTimeout(check, 200);
      }
    };
    check();
  });

  const fetchStudentInfo = () => fetchJson("/student/for-std/student-portrait/getStdInfo");
  const studentIdOf = (info) => String(info && info.student && info.student.id || "");
  const cleanStudentCode = (value) => {
    const s = String(value == null ? "" : value).trim();
    return /^[A-Za-z0-9_-]{3,40}$/.test(s) ? s : "";
  };
  const studentCodeFrom = (obj) => {
    if (!obj || typeof obj !== "object") return "";
    const direct = cleanStudentCode(obj.code || obj.studentCode || obj.stdCode || obj.xh ||
      obj.studentNo || obj.username || obj.userName || obj.account);
    if (direct) return direct;
    for (const key of ["student", "studentTableVm", "data", "user", "accountInfo"]) {
      if (obj[key] && typeof obj[key] === "object") {
        const nested = studentCodeFrom(obj[key]);
        if (nested) return nested;
      }
    }
    return "";
  };
  const fetchAccountCode = async () => {
    try {
      const info = await fetchJson("/student/home/get-account-login-info");
      return studentCodeFrom(info);
    } catch (ignored) {
      return "";
    }
  };

  const fetchTimetable = async (semesterId, studentId) => {
    const data = await fetchJson("/student/for-std/course-table/semester/" +
      encodeURIComponent(semesterId) + "/print-data/" + encodeURIComponent(studentId));
    const table = data && data.studentTableVm;
    if (table && table.id != null && String(table.id) !== studentId) {
      throw new Error("Student timetable mismatch");
    }
    return data;
  };

  const dateValue = (value) => /^\d{4}-\d{2}-\d{2}$/.test(String(value || ""))
    ? String(value) : "";
  const localDateString = (date) => {
    const value = date || new Date();
    return value.getFullYear() + "-" + String(value.getMonth()+1).padStart(2,"0") + "-" + String(value.getDate()).padStart(2,"0");
  };

  const lastActivityDate = (semester, printData) => {
    const startDate = dateValue(semester && semester.startDate);
    if (!startDate) return "";
    const table = printData && printData.studentTableVm;
    const activities = table && Array.isArray(table.activities) ? table.activities : [];
    const start = new Date(startDate + "T00:00:00Z");
    let lastOffset = 13;
    activities.forEach((activity) => {
      const weekday = Number.parseInt(activity && activity.weekday, 10);
      if (weekday < 1 || weekday > 7) return;
      (Array.isArray(activity.weekIndexes) ? activity.weekIndexes : []).forEach((value) => {
        const week = Number.parseInt(value, 10);
        if (Number.isFinite(week) && week > 0) {
          lastOffset = Math.max(lastOffset, (week - 1) * 7 + weekday - 1);
        }
      });
    });
    start.setUTCDate(start.getUTCDate() + lastOffset);
    return start.toISOString().slice(0, 10);
  };

  const chooseInitialSemester = (semesters, today) => {
    const sorted = semesters.slice().filter((semester) =>
      semester && dateValue(semester.startDate)).sort((left, right) =>
      dateValue(left.startDate).localeCompare(dateValue(right.startDate)));
    if (!sorted.length) throw new Error("No dated semester");
    const containing = sorted.find((semester) => {
      const start = dateValue(semester.startDate);
      const end = dateValue(semester.endDate);
      return start <= today && (!end || today <= end);
    });
    if (containing) return { sorted, index: sorted.indexOf(containing) };
    const nextIndex = sorted.findIndex((semester) => dateValue(semester.startDate) > today);
    return { sorted, index: nextIndex >= 0 ? nextIndex : sorted.length - 1 };
  };

  // Only a grades-only first sync needs an extra lookup. The timetable header
  // identifies the student even when getStdInfo is unavailable for this account.
  const gradeProfile = async (semesters, studentId) => {
    const today = localDateString();
    const term = semesters.find(s => s && s.id && s.startDate <= today && today <= s.endDate)
      || semesters.find(s => s && s.id);
    if (!term) return null;
    try {
      const data = await fetchTimetable(term.id, studentId);
      const table = data && data.studentTableVm;
      return table && String(table.id) === studentId && typeof table.name === "string"
        ? { student: { name: table.name, code: table.code || table.studentCode || "" } } : null;
    } catch (error) {
      if (error && error.accountLocked) throw error;
      return null;
    }
  };

  const collectGrades = async () => {
    const sheetHtml = await fetchText("/student/for-std/grade/sheet/");
    const sheetId = extractStudentId(sheetHtml);
    const studentInfo = sheetId ? null : await fetchStudentInfo();
    const studentId = sheetId || studentIdOf(studentInfo);
    if (!studentId) throw new Error("Student id unavailable");
    const semesters = extractSemesters(sheetHtml);
    // A small batch avoids overwhelming the portal. Track failures so a partial
    // transcript is never mistaken for a complete update by the caller.
    const gradeResponses = [];
    let failedSemesters = 0;
    for (let offset = 0; offset < semesters.length; offset += 4) {
      const batch = semesters.slice(offset, offset + 4).filter((semester) =>
        semester && semester.id);
      const responses = await Promise.all(batch.map(async (semester) => {
        try {
          const response = await fetchJson(
            "/student/for-std/grade/sheet/info/" + encodeURIComponent(studentId) +
            "?semester=" + encodeURIComponent(semester.id));
          const block = response && response.semesterId2studentGrades;
          if (!block || typeof block !== "object" || !Object.values(block).every(Array.isArray)) {
            failedSemesters++;
            return null;
          }
          return response;
        } catch (ignored) {
          failedSemesters++;
          return null;
        }
      }));
      responses.forEach((response) => {
        if (response) gradeResponses.push(response);
      });
    }
    if (!gradeResponses.length) throw new Error("No grade response");
    const portrait = "/student/for-std/student-portrait/";
    const query = "?studentAssoc=" + encodeURIComponent(studentId);
    const [gpaResponse, rankResponse, studentProfile] = await Promise.all([
      fetchJson(portrait + "getMyGpa" + query).catch(() => null),
      fetchJson(portrait + "getMyGradesByProgram" + query).catch(() => null),
      __NEEDS_PROFILE__ ? gradeProfile(semesters, studentId) : null
    ]);
    const studentCode = studentCodeFrom(studentProfile) || studentCodeFrom(studentInfo) ||
      await fetchAccountCode();
    return {
      phase: "grade_api_raw",
      gradeResponses,
      studentProfile: studentProfile || studentInfo,
      studentId,
      studentCode,
      gpaResponse,
      rankResponse,
      complete: failedSemesters === 0,
      failedSemesterCount: failedSemesters
    };
  };

  const hasTimetableActivities = (data) => {
    const table = data && data.studentTableVm;
    const activities = (table && Array.isArray(table.activities) ? table.activities : null)
      || (data && Array.isArray(data.activities) ? data.activities : []);
    return activities.length > 0;
  };

  const collectSchedule = async () => {
    const pageHtml = await fetchText("/student/for-std/course-table");
    const studentId = extractStudentId(pageHtml) || await waitForScheduleStudentId() ||
      studentIdOf(await fetchStudentInfo());
    if (!studentId) throw new Error("Student id unavailable");
    const allSemesters = extractSemesters(pageHtml);
    const today = localDateString(new Date());
    const choice = chooseInitialSemester(allSemesters, today);

    // 保留全部有有效 id 的学期（按 startDate 升序排列，含过去、当前与未来学期）。
    const seenIds = new Set();
    const candidates = [];
    const pushCandidate = (sem) => {
      if (!sem || sem.id == null) return;
      const idStr = String(sem.id).trim();
      if (!idStr || seenIds.has(idStr)) return;
      seenIds.add(idStr);
      candidates.push(sem);
    };
    choice.sorted.forEach(pushCandidate);
    allSemesters.forEach(pushCandidate);

    // 先按原逻辑确定当前主学期（含考试周跨期推进），保证主学期一定有效。
    let index = choice.index;
    let semester;
    let printData;
    const fetchedMap = new Map();
    while (true) {
      const rawSem = choice.sorted[index];
      const semIdStr = String(rawSem.id).trim();
      const [detailedSem, data] = await Promise.all([
        fetchJson("/student/ws/semester/get/" + encodeURIComponent(semIdStr)).catch(() => rawSem),
        fetchTimetable(semIdStr, studentId)
      ]);
      semester = detailedSem || rawSem;
      printData = data;
      fetchedMap.set(semIdStr, { semester, printData });
      // 是否翻到下一学期以教务 endDate 为准（含考试周）；缺失时才按最后一
      // 项排课推算，避免考试周期间被误判为学期已结束。
      const effectiveEnd = dateValue(semester && semester.endDate)
        || lastActivityDate(semester, printData);
      if (!effectiveEnd || today <= effectiveEnd || index >= choice.sorted.length - 1) break;
      index++;
    }
    const primarySemesterId = String(
      (semester && (semester.id != null ? semester.id : semester.code)) || ""
    ).trim();

    // 分批并发拉取其余所有学期（过去 + 未来），仅对确实有课的学期补拉精确起止日期。
    const remaining = candidates.filter((sem) => !fetchedMap.has(String(sem.id).trim()));
    for (let offset = 0; offset < remaining.length; offset += 4) {
      const batch = remaining.slice(offset, offset + 4);
      const batchResults = await Promise.all(batch.map(async (rawSem) => {
        const semIdStr = String(rawSem.id).trim();
        try {
          const data = await fetchTimetable(semIdStr, studentId);
          if (!hasTimetableActivities(data)) {
            return { semIdStr, semester: rawSem, printData: data };
          }
          const detailed = await fetchJson("/student/ws/semester/get/" + encodeURIComponent(semIdStr))
            .catch(() => rawSem);
          return { semIdStr, semester: detailed || rawSem, printData: data };
        } catch (error) {
          if (error && error.accountLocked) throw error;
          return null;
        }
      }));
      batchResults.forEach((item) => {
        if (item) fetchedMap.set(item.semIdStr, item);
      });
    }

    const semesterPayloads = [];
    candidates.forEach((rawSem) => {
      const semIdStr = String(rawSem.id).trim();
      const entry = fetchedMap.get(semIdStr);
      if (!entry || !entry.printData) return;
      if (semIdStr === primarySemesterId || hasTimetableActivities(entry.printData)) {
        semesterPayloads.push({
          semester: entry.semester || rawSem,
          printData: entry.printData
        });
      }
    });

    // 考试安排在课表读取完成后顺序拉取，避免与课表接口并发触发教务风控；
    // 依次尝试 exam-arrange/info/{studentId}、无扩展头重试、exam-arrange 入口页
    // 以及学生画像 getExamInfos 接口。失败时保持 null，原生层据此保留旧数据；
    // 确认页面有效且确实无考试时返回空数组。
    const examResult = await collectExams(studentId);
    const studentCode = studentCodeFrom(printData) || await fetchAccountCode();
    return {
      phase: "schedule_api_raw",
      semester,
      printData,
      semesterPayloads,
      primarySemesterId,
      examRows: examResult.rows,
      examDiag: examResult.diag,
      studentId,
      studentCode
    };
  };

  const padClock = (value) => {
    const match = String(value == null ? "" : value).trim().match(/^(\d{1,2}):(\d{2})/);
    if (!match) return "";
    return match[1].padStart(2, "0") + ":" + match[2];
  };

  const normalizeExamDate = (value) => {
    const match = String(value == null ? "" : value).trim().match(/(\d{4})[-/.年](\d{1,2})[-/.月](\d{1,2})/);
    if (!match) return "";
    return match[1] + "-" + match[2].padStart(2, "0") + "-" + match[3].padStart(2, "0");
  };

  const parseExamTimeSpan = (value) => {
    const source = String(value == null ? "" : value).replace(/\s+/g, " ").trim();
    const match = source.match(
      /(\d{4}[-/.年]\d{1,2}[-/.月]\d{1,2})日?\s*(?:\([^)]*\)|（[^）]*）)?\s*(\d{1,2}:\d{2})\s*[~\-–—至]\s*(\d{1,2}:\d{2})/
    );
    if (!match) return null;
    const date = normalizeExamDate(match[1]);
    const startTime = padClock(match[2]);
    const endTime = padClock(match[3]);
    return date && startTime ? { date, startTime, endTime } : null;
  };

  const normalizeExamRecord = (item) => {
    if (!item || typeof item !== "object") return null;
    const courseObj = item.course && typeof item.course === "object" ? item.course : null;
    const lessonObj = item.lesson && typeof item.lesson === "object" ? item.lesson : null;
    const roomObj = item.room && typeof item.room === "object" ? item.room : null;
    const name = String(
      item.name || item.courseNameZh || item.courseName ||
      (courseObj && (courseObj.nameZh || courseObj.name)) ||
      (lessonObj && (lessonObj.courseNameZh || lessonObj.courseName || lessonObj.nameZh || lessonObj.name)) ||
      item.lessonNameZh || item.lessonName || ""
    ).trim();
    let date = normalizeExamDate(item.date || item.examDate || item.startDate);
    let startTime = padClock(item.startTime || item.beginTime || item.examStartTime);
    let endTime = padClock(item.endTime || item.finishTime || item.examEndTime);
    const combinedTime = item.examTime || item.time || item.examTimeStr || item.dateTime || "";
    const parsedSpan = parseExamTimeSpan(combinedTime);
    if (parsedSpan) {
      if (!date) date = parsedSpan.date;
      if (!startTime) startTime = parsedSpan.startTime;
      if (!endTime) endTime = parsedSpan.endTime;
    } else if (!date || !startTime) {
      const startDt = String(item.startDateTime || item.examBeginTime || item.startTime || "").trim();
      const endDt = String(item.endDateTime || item.examEndTime || item.endTime || "").trim();
      const startMatch = startDt.match(/(\d{4}[-/.]\d{1,2}[-/.]\d{1,2})[T\s]+(\d{1,2}:\d{2})/);
      if (startMatch) {
        if (!date) date = normalizeExamDate(startMatch[1]);
        if (!startTime) startTime = padClock(startMatch[2]);
      }
      const endMatch = endDt.match(/(\d{1,2}:\d{2})/);
      if (endMatch && !endTime) endTime = padClock(endMatch[1]);
    }
    if (!name || !date) return null;
    const locParts = [];
    const pushLoc = (val) => {
      const cleaned = String(val == null ? "" : val).replace(/\s+/g, " ").trim();
      if (cleaned && cleaned !== "null" && cleaned !== "undefined" && !locParts.includes(cleaned)) {
        locParts.push(cleaned);
      }
    };
    if (typeof item.location === "string" && item.location.trim()) {
      pushLoc(item.location);
    } else {
      pushLoc(item.campusName || item.campus || (roomObj && roomObj.campusName));
      pushLoc(item.buildingName || item.building || (roomObj && roomObj.buildingName));
      pushLoc(item.examRoomName || item.examRoom || item.roomName ||
        (typeof item.room === "string" ? item.room : roomObj && (roomObj.nameZh || roomObj.name)) ||
        item.place || item.address);
    }
    const seat = String(item.seat || item.seatNo || item.seatNumber || "").trim();
    const type = String(item.type || item.examTypeName || item.examType || item.examBatchName || "").trim();
    return {
      name,
      date,
      startTime,
      endTime,
      location: locParts.join(" "),
      seat: seat === "null" || seat === "undefined" ? "" : seat,
      type: type === "null" || type === "undefined" ? "" : type,
      finished: !!item.finished
    };
  };

  const extractScriptExamRows = (html) => {
    const source = String(html || "");
    const patterns = [
      /(?:var|const|let)\s+studentExamList\s*=\s*JSON\.parse\(\s*'([\s\S]*?)'\s*\)/,
      /(?:var|const|let)\s+studentExamList\s*=\s*(\[[\s\S]*?\])\s*;/,
      /studentExamList\s*[:=]\s*(\[[\s\S]*?\])\s*[;,}\n]/
    ];
    for (const pattern of patterns) {
      const match = source.match(pattern);
      if (!match || !match[1]) continue;
      try {
        const rawText = pattern === patterns[0] ? decodeJavascriptString(match[1]) : match[1];
        const parsed = JSON.parse(rawText);
        if (Array.isArray(parsed)) {
          return parsed.map(normalizeExamRecord).filter(Boolean);
        }
      } catch (ignored) {}
    }
    return null;
  };

  // 解析考试信息页面 #exams 表格：每行的 .time 为 "yyyy-MM-dd HH:mm~HH:mm"，
  // 第一个 td 内其余 span 是校区/楼栋/教室，第二个 td 是课程名与考试类型标签，
  // 行 class finished/unfinished 标记是否已结束。页面不是合法考试页时返回 null，
  // 防止重定向或异常响应清空本地已保存的考试数据。
  const collectExamRows = (html) => {
    const source = String(html || "");
    const doc = new DOMParser().parseFromString(source, "text/html");
    if (doc.querySelector('input[type="password"]')) return null;
    const examTable = doc.querySelector("#exams");
    const pageText = String(doc.body ? doc.body.textContent : "");
    const hasExamMarkers = !!examTable ||
      /studentExamList|exam-arrange|考试安排|我的考试|暂无考试|考试信息/.test(source) ||
      /考试安排|我的考试|暂无考试/.test(pageText);
    if (!hasExamMarkers) return null;

    const rows = [];
    const trList = examTable
      ? examTable.querySelectorAll("tbody tr, tr")
      : doc.querySelectorAll("table tbody tr");
    trList.forEach((tr) => {
      if (tr.querySelector("th")) return;
      const timeEl = tr.querySelector(".time");
      let span = timeEl ? parseExamTimeSpan(timeEl.textContent) : null;
      if (!span) {
        const cells = tr.querySelectorAll("td");
        for (const cell of cells) {
          span = parseExamTimeSpan(cell.textContent);
          if (span) break;
        }
      }
      if (!span) return;
      let location = "";
      let seat = "";
      const firstCell = (timeEl && timeEl.parentElement) || tr.querySelector("td:first-child");
      if (firstCell) {
        const parts = [];
        firstCell.querySelectorAll("div:not(.time) span").forEach((el) => {
          const t = String(el.textContent || "").trim();
          if (t && !parts.includes(t)) parts.push(t);
        });
        if (!parts.length) {
          firstCell.querySelectorAll("div:not(.time), p:not(.time)").forEach((el) => {
            const t = String(el.textContent || "").replace(/\s+/g, " ").trim();
            if (t && !parseExamTimeSpan(t) && !parts.includes(t)) parts.push(t);
          });
        }
        location = parts.join(" ");
      }
      const seatEl = tr.querySelector(".seat, [class*='seat']");
      if (seatEl) {
        seat = String(seatEl.textContent || "").replace(/^座位[号]?[：:\s]*/, "").trim();
      } else {
        const seatMatch = String(tr.textContent || "").match(/座位[号]?[：:\s]*([A-Za-z0-9-]{1,12})/);
        if (seatMatch) seat = seatMatch[1].trim();
      }
      let name = "";
      let type = "";
      const nameCell = tr.querySelector("td:nth-child(2)");
      if (nameCell) {
        const tagEl = nameCell.querySelector(".tag-span, .tag, .badge, .label");
        type = String(tagEl && tagEl.textContent || "").trim();
        const firstSpan = nameCell.querySelector("span:not(.tag-span)");
        name = String(firstSpan && firstSpan.textContent || "").trim();
        if (!name) {
          const clone = nameCell.cloneNode(true);
          clone.querySelectorAll(".tag-span, .tag, .badge, .label").forEach((el) => el.remove());
          name = String(clone.textContent || "").replace(/\s+/g, " ").trim();
        }
      }
      if (!name) return;
      rows.push({
        name,
        date: span.date,
        startTime: span.startTime,
        endTime: span.endTime,
        location,
        seat,
        type,
        finished: tr.classList.contains("finished")
      });
    });

    const scriptRows = extractScriptExamRows(source);
    if (!rows.length && scriptRows && scriptRows.length) {
      return scriptRows;
    }
    if (rows.length && scriptRows && scriptRows.length) {
      rows.forEach((row) => {
        const match = scriptRows.find((candidate) =>
          candidate.name === row.name && candidate.date === row.date);
        if (!match) return;
        if (!row.seat && match.seat) row.seat = match.seat;
        if (!row.location && match.location) row.location = match.location;
        if (!row.type && match.type) row.type = match.type;
      });
    }
    return rows;
  };

  const findExamArrays = (value, depth, seen, out) => {
    if (!value || typeof value !== "object" || depth > 5 || seen.has(value)) return;
    seen.add(value);
    if (Array.isArray(value)) {
      if (value.length === 0 || value.some((item) => item && typeof item === "object" && !Array.isArray(item))) {
        out.push(value);
      }
      return;
    }
    for (const key of Object.keys(value)) {
      findExamArrays(value[key], depth + 1, seen, out);
    }
  };

  const describeShape = (value, depth) => {
    if (value == null) return "null";
    if (Array.isArray(value)) {
      if (!value.length) return "[]";
      return "[" + value.length + ":" + (depth < 2 ? describeShape(value[0], depth + 1) : typeof value[0]) + "]";
    }
    if (typeof value === "object") {
      const keys = Object.keys(value).slice(0, 10);
      if (depth >= 2) return "{" + keys.join(",") + "}";
      return "{" + keys.map((k) => k + ":" + describeShape(value[k], depth + 1)).join(",") + "}";
    }
    return typeof value;
  };

  const shortErrorTag = (error) => {
    const msg = String(error && error.message || error || "");
    const http = msg.match(/HTTP\s+(\d+)/);
    if (http) return "http" + http[1];
    if (error && error.name === "AbortError" || /abort/i.test(msg)) return "timeout";
    return String(error && error.name || "err").slice(0, 18);
  };

  const extractPortraitExamRows = (payload) => {
    if (!payload) return null;
    const arrays = [];
    findExamArrays(payload, 0, new Set(), arrays);
    if (!arrays.length) return null;
    const out = [];
    for (const arr of arrays) {
      const normalized = arr.map(normalizeExamRecord).filter(Boolean);
      if (normalized.length) out.push(...normalized);
    }
    return out;
  };

  const collectExams = async (studentId) => {
    const encodedId = encodeURIComponent(studentId);
    const htmlAttempts = [
      { tag: "arrange-info", url: "/student/for-std/exam-arrange/info/" + encodedId, options: { timeoutMs: 30000 } },
      { tag: "arrange-entry", url: "/student/for-std/exam-arrange", options: { omitSharedToken: true, timeoutMs: 30000 } }
    ];
    let verifiedEmpty = false;
    let diagParts = [];
    for (const attempt of htmlAttempts) {
      try {
        const html = await fetchText(attempt.url, attempt.options);
        const parsed = collectExamRows(html);
        if (parsed && parsed.length) {
          return { rows: parsed, diag: attempt.tag + ":" + parsed.length };
        }
        if (parsed) {
          verifiedEmpty = true;
          diagParts.push(attempt.tag + ":0");
          break;
        }
        diagParts.push(attempt.tag + ":invalid(len=" + String(html || "").length + ")");
      } catch (error) {
        if (error && error.accountLocked) throw error;
        diagParts.push(attempt.tag + ":" + shortErrorTag(error));
      }
    }
    const jsonAttempts = [
      { tag: "portrait-assoc", url: "/student/for-std/student-portrait/getExamInfos?studentAssoc=" + encodedId, options: {} }
    ];
    for (const attempt of jsonAttempts) {
      try {
        const json = await fetchJson(attempt.url, attempt.options);
        const parsed = extractPortraitExamRows(json);
        if (parsed && parsed.length) {
          return { rows: parsed, diag: attempt.tag + ":" + parsed.length };
        }
        if (parsed) {
          verifiedEmpty = true;
          diagParts.push(attempt.tag + ":0(" + describeShape(json, 0) + ")");
          break;
        }
        diagParts.push(attempt.tag + ":invalid(" + describeShape(json, 0) + ")");
      } catch (error) {
        if (error && error.accountLocked) throw error;
        diagParts.push(attempt.tag + ":" + shortErrorTag(error));
      }
    }
    return {
      rows: verifiedEmpty ? [] : null,
      diag: diagParts.join(" | ") || "none"
    };
  };

  const electricityApiResponse = (rootVue) => {
    const queue = rootVue ? [rootVue] : [];
    const visited = new Set();
    while (queue.length && visited.size < 100) {
      const component = queue.shift();
      if (!component || visited.has(component)) continue;
      visited.add(component);
      const data = component.$data || {};
      const candidates = [
        component.aboutEleric && component.aboutEleric.electricInfo,
        data.aboutEleric && data.aboutEleric.electricInfo,
        component.electricInfo,
        data.electricInfo
      ];
      for (const showData of candidates) {
        if (showData && typeof showData === "object" &&
            Object.prototype.hasOwnProperty.call(showData, "当前剩余电量")) {
          return { map: { showData } };
        }
      }
      (component.$children || []).forEach((child) => queue.push(child));
    }
    return null;
  };

  const launch = (collector) => {
    const current = state();
    if (current && current.status === "done") return JSON.stringify(current.result);
    if (current && current.status === "locked") return accountLockedResult();
    if (current && current.status === "error") {
      return result("target_error", {
        target: mode,
        message: current.message || "接口读取失败",
        diag: current.diag || ""
      });
    }
    if (current && current.status === "loading") return result("api_waiting");
    const next = setState({ status: "loading", startedAt: Date.now() });
    collector().then((value) => {
      next.status = "done";
      next.result = value;
    }).catch((error) => {
      if (error && error.accountLocked) {
        next.status = "locked";
        next.message = "账号已被锁定";
        return;
      }
      next.status = "error";
      next.message = String(error && error.message || error || "接口读取失败");
      next.diag = String(error && error.diag || "");
    });
    return result("api_waiting");
  };

  if (mode === "grades" || mode === "schedule") {
    if (host !== "jwxt.nwpu.edu.cn") return result("api_unavailable");
    if (path === "/student/home" && allowNavigation) {
      location.replace(location.origin + (mode === "grades"
        ? "/student/for-std/grade/sheet/" : "/student/for-std/course-table"));
      return result("clicked", { clicked: "direct_api_" + mode });
    }
    const onTarget = mode === "grades"
      ? path.includes("/student/for-std/grade/sheet")
      : path.includes("/student/for-std/course-table");
    if (!onTarget) return result("api_unavailable");
    return launch(mode === "grades" ? collectGrades : collectSchedule);
  }

  if (mode === "electricity") {
    if (host !== "yktapp.nwpu.edu.cn") return result("api_unavailable");
    if (path.startsWith("/plat")) {
      const token = new URL(location.href).searchParams.get("synjones-auth") ||
        sessionStorage.getItem("access_token") || "";
      if (token && allowNavigation) {
        const target = location.origin + "/jfdt/charge/feeitem/toAppitem" +
          "?feeitemid=182&synjones-auth=" + encodeURIComponent(token) +
          "&appId=36&loginFrom=h5&type=app";
        location.replace(target);
        return result("clicked", { clicked: "direct_electricity_api" });
      }
      return result("api_unavailable");
    }
    if (!path.startsWith("/jfdt/")) return result("api_unavailable");
    const app = document.querySelector("#app");
    const vue = app && app.__vue__;
    const response = electricityApiResponse(vue);
    return response
      ? result("electricity_api_raw", { response })
      : result("api_waiting");
  }

  // ---------------------------------------------------------------- bus --
  // 校车（后勤通勤车）H5：所有接口都是 POST + x-www-form-urlencoded，
  // 身份参数 no/GH 取自 localStorage.NO，可由原生层注入的 BUS_NO 兜底。
  // 详见 docs/HQ_BUS_API.md。

  const cleanBusIdentity = (candidate) => {
    const value = String(candidate == null ? "" : candidate).trim();
    return /^[A-Za-z0-9_-]{3,40}$/.test(value) ? value : "";
  };

  const busIdentityCandidates = () => {
    const out = [];
    const push = (raw) => {
      const cleaned = cleanBusIdentity(raw);
      if (cleaned && !out.includes(cleaned)) out.push(cleaned);
    };
    const pushQuery = (queryString) => {
      if (!queryString) return;
      try {
        const params = new URLSearchParams(queryString);
        push(params.get("no") || params.get("NO") || params.get("gh") || params.get("GH"));
      } catch (ignored) {}
    };
    pushQuery(location.search || "");
    const hash = String(location.hash || "");
    const hashQ = hash.indexOf("?");
    if (hashQ >= 0) pushQuery(hash.slice(hashQ + 1));
    try { push(localStorage.getItem("NO")); } catch (ignored) {}
    push(BUS_NO);
    try { push(window.__aoxiangBusNo); } catch (ignored) {}
    for (const key of ["no", "GH", "gh", "userNo", "userCode", "studentNo", "xh"]) {
      try { push(localStorage.getItem(key)); } catch (ignored) {}
      try { push(sessionStorage.getItem(key)); } catch (ignored) {}
    }
    try { push(sessionStorage.getItem("NO")); } catch (ignored) {}
    try {
      const vue = document.querySelector("#app") && document.querySelector("#app").__vue__;
      const query = vue && vue.$route && vue.$route.query;
      if (query) push(query.no || query.NO || query.gh || query.GH);
      const st = vue && vue.$store && vue.$store.state;
      if (st && typeof st === "object") {
        push(st.no || st.NO || st.gh || st.GH || st.userNo || st.studentNo);
        if (st.user && typeof st.user === "object") {
          push(st.user.no || st.user.NO || st.user.gh || st.user.GH || st.user.code);
        }
      }
    } catch (ignored) {}
    return out;
  };

  const busStorageKeySummary = () => {
    const ls = [];
    const ss = [];
    try {
      for (let i = 0; i < localStorage.length && ls.length < 12; i++) ls.push(localStorage.key(i));
    } catch (ignored) {}
    try {
      for (let i = 0; i < sessionStorage.length && ss.length < 12; i++) ss.push(sessionStorage.key(i));
    } catch (ignored) {}
    return "ls=[" + ls.join(",") + "] ss=[" + ss.join(",") + "]";
  };

  const busIdentity = () => {
    const candidates = busIdentityCandidates();
    const value = candidates.length ? candidates[0] : "";
    if (value) {
      try { localStorage.setItem("NO", value); } catch (ignored) {}
    }
    return value;
  };

  const busBody = (fields) => Object.keys(fields)
    .map((key) => encodeURIComponent(key) + "=" + encodeURIComponent(String(fields[key] == null ? "" : fields[key])))
    .join("&") + "&";

  const busPost = async (path, fields) => {
    const response = await fetchResponse(path, {
      method: "POST",
      headers: {
        "Content-Type": "application/x-www-form-urlencoded",
        Accept: "application/json, text/plain, */*"
      },
      body: busBody(fields)
    });
    if (!response.ok) throw new Error("HTTP " + response.status + " " + path);
    return response.json();
  };

  const busDate = (date) =>
    date.getFullYear() + "/" + (date.getMonth() + 1) + "/" + date.getDate();

  const busIsoDate = (date) =>
    date.getFullYear() + "-" + String(date.getMonth() + 1).padStart(2, "0") + "-" +
    String(date.getDate()).padStart(2, "0");

  const busItems = (response) => {
    const data = response && response.data;
    return Array.isArray(data) ? data : [];
  };

  const busReservationList = (response) => {
    if (!response || response.data == null) return null;
    const data = response.data;
    if (Array.isArray(data)) return data;
    if (typeof data !== "object") return null;
    for (const key of ["list", "List", "rows", "Rows", "data", "Data", "items", "Items"]) {
      if (Array.isArray(data[key])) return data[key];
    }
    return null;
  };

  const busResponseError = (response) => {
    if (!response) return "校车接口无响应";
    const values = [
      response.message, response.msg, response.Message, response.Msg,
      response.error, response.errorMessage, response.ErrorMessage,
      response.tip, response.title,
      response.data && response.data.message,
      response.data && response.data.msg,
      response.data && response.data.Message,
      response.data && response.data.Msg
    ];
    for (const value of values) {
      const text = String(value == null ? "" : value).replace(/\s+/g, " ").trim();
      if (text && text !== "null" && text !== "undefined") return text;
    }
    return "校车接口返回失败";
  };

  const busFailed = (response) => !response || response.isSuccess === false ||
    String(response.isSuccess).toLowerCase() === "false";

  const isUnknownBusUser = (message) =>
    /用户不存在|工号不存在|未找到用户|未找到该用户|账号不存在/.test(String(message || ""));

  const collectBus = async () => {
    const candidates = busIdentityCandidates();
    const diagParts = ["cands=" + candidates.length, busStorageKeySummary()];
    let no = candidates.length ? candidates[0] : "";
    if (!no) {
      const err = new Error("校车身份参数缺失，请先成功更新课表后重试");
      err.diag = diagParts.join(" | ");
      throw err;
    }
    try { localStorage.setItem("NO", no); } catch (ignored) {}

    // Verify candidate identities via GetIcon; keep every candidate not explicitly
    // rejected as an unknown user so we can retry GetMyAppointment if needed.
    let identityError = "";
    let iconResponse = null;
    const usableCandidates = [];
    for (let idx = 0; idx < candidates.length; idx++) {
      const candidate = candidates[idx];
      try {
        const probe = await busPost("/api/GetIcon", { GH: candidate, no: candidate });
        const error = busFailed(probe) ? busResponseError(probe) : "";
        if (!isUnknownBusUser(error)) {
          if (!iconResponse) iconResponse = probe;
          usableCandidates.push(candidate);
          diagParts.push("icon#" + idx + ":ok(len=" + candidate.length + ")");
        } else {
          if (!identityError) identityError = error;
          diagParts.push("icon#" + idx + ":unknown(len=" + candidate.length + ")");
        }
      } catch (error) {
        usableCandidates.push(candidate);
        diagParts.push("icon#" + idx + ":err");
      }
    }
    if (usableCandidates.length) {
      no = usableCandidates[0];
      identityError = "";
    }
    try { localStorage.setItem("NO", no); } catch (ignored) {}
    diagParts.push("noLen=" + no.length);
    const today = new Date();
    const tomorrow = new Date(today.getTime() + 24 * 3600 * 1000);

    // 我的预约：先查默认「待核验」与不带状态的全部查询；若不带状态失败或结果为空，
    // 再补查常见状态枚举；若有其他候选工号/学号且当前为空，也自动尝试一次。
    const reservations = [];
    const seen = new Set();
    let reservationError = identityError;
    let reservationRequests = 0;
    const queryReservationStatus = async (targetNo, status, prefix) => {
      const tag = (prefix || "") + (status || "ALL");
      let response;
      try {
        response = await busPost("/api/GetMyAppointment", { YYRGH: targetNo, YYZT: status, no: targetNo });
      } catch (error) {
        const msg = String(error && error.message || error || "").trim();
        diagParts.push(tag + ":err(" + msg.slice(0, 24) + ")");
        if (!reservationError) reservationError = msg;
        return false;
      }
      const list = busReservationList(response);
      if (busFailed(response) || !list) {
        const msg = busResponseError(response);
        diagParts.push(tag + ":fail(" + msg.slice(0, 24) + ")");
        if (!reservationError) reservationError = msg;
        return false;
      }
      reservationRequests += 1;
      diagParts.push(tag + ":" + list.length);
      list.forEach((item) => {
        const key = JSON.stringify(item);
        if (seen.has(key)) return;
        seen.add(key);
        reservations.push(item);
      });
      return true;
    };

    const queryReservationsFor = async (targetNo, prefix) => {
      await queryReservationStatus(targetNo, "待核验", prefix);
      const allOk = await queryReservationStatus(targetNo, "", prefix);
      if (!allOk || reservations.length === 0) {
        await queryReservationStatus(targetNo, "已预约", prefix);
        await queryReservationStatus(targetNo, "待审核", prefix);
        await queryReservationStatus(targetNo, "已核验", prefix);
      }
    };

    await queryReservationsFor(no, "");
    if (reservations.length === 0 && usableCandidates.length > 1) {
      for (let idx = 1; idx < usableCandidates.length && reservations.length === 0; idx++) {
        const alt = usableCandidates[idx];
        await queryReservationsFor(alt, "alt" + idx + ":");
        if (reservations.length > 0) {
          no = alt;
          try { localStorage.setItem("NO", no); } catch (ignored) {}
          diagParts.push("switchedAlt=" + idx + "(len=" + no.length + ")");
        }
      }
    }
    if (reservationRequests > 0) {
      reservationError = "";
    }
    if (reservations.length && reservations[0] && typeof reservations[0] === "object") {
      diagParts.push("keys=" + Object.keys(reservations[0]).slice(0, 20).join(","));
    }

    let routesResponse = null;
    try {
      routesResponse = await busPost("/api/GetRouteByType", { type: "通勤车", no });
      // Routes are auxiliary to “我的预约”; only report their error when the
      // appointment requests also produced no usable response.
    } catch (error) {
      if (!reservationError && reservationRequests === 0) {
        reservationError = String(error && error.message || error || "").trim();
      }
    }
    if (!reservationError && reservationRequests === 0 && busFailed(routesResponse)) {
      reservationError = busResponseError(routesResponse);
    }
    const routesComplete = !!(routesResponse && !busFailed(routesResponse) &&
      routesResponse.data && Array.isArray(routesResponse.data.filteredBusRoutes));
    const routes = routesComplete &&
      Array.isArray(routesResponse.data.filteredBusRoutes)
      ? routesResponse.data.filteredBusRoutes : [];

    // 只取今明两天的班次，避免把预约提醒变成批量扫描。
    const groups = [];
    let tripRequests = 0;
    let tripResponses = 0;
    for (const route of routes) {
      for (const day of [today, tomorrow]) {
        tripRequests += 1;
        let response;
        try {
          response = await busPost("/api/GetReserveInfoList", {
            rq: busDate(day),
            xllx: "通勤车",
            xlId: route.Objid,
            gh: no,
            no
          });
        } catch (ignored) {
          continue;
        }
        if (busFailed(response) || !Array.isArray(response.data)) continue;
        tripResponses += 1;
        const items = busItems(response);
        if (!items.length) continue;
        groups.push({
          date: busIsoDate(day),
          routeId: route.Objid || "",
          routeName: route.Name || "",
          items
        });
      }
    }

    return {
      phase: "bus_api_raw",
      no,
      icon: iconResponse,
      routes: routesResponse,
      reservations: {
        isSuccess: reservationRequests > 0,
        data: { list: reservations },
        message: reservationError
      },
      tripGroups: groups,
      routesComplete,
      reservationsComplete: reservationRequests > 0,
      tripsComplete: routesComplete && tripResponses === tripRequests,
      reservationError,
      reservationDiag: diagParts.join(" | ")
    };
  };

  if (mode === "bus") {
    if (host !== "hq-bus.nwpu.edu.cn") return result("api_unavailable");
    if (!path.startsWith("/h5")) {
      if (!allowNavigation) return result("api_unavailable");
      location.replace(location.origin + "/h5/");
      return result("clicked", { clicked: "direct_api_bus" });
    }
    if (!document.querySelector("#app")) return result("api_waiting");
    return launch(collectBus);
  }

  return result("api_unavailable");
})("__MODE__");
