// Injected as source into the authenticated WebView. Keep all dependencies local.
async function collectCampusExams(student, request) {
  const decodeJavascriptString = (value) => {
    const normalized = String(value || "").replace(/\\'/g, "'");
    return JSON.parse('"' + normalized + '"');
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
      /(\d{4}[-/.年]\d{1,2}[-/.月]\d{1,2})日?\s*(?:\([^)]*\)|（[^）]*）)?\s*(\d{1,2}:\d{2})(?::\d{2})?\s*[~～\-–—至]\s*(\d{1,2}:\d{2})/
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
    if (!name || !date || !startTime) return null;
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
      finished: item.finished === true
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
          return normalizeRows(parsed);
        }
      } catch (ignored) {}
    }
    return null;
  };


  function normalizeRows(items) {
    const rows = items.map(normalizeExamRecord)
    if (rows.some(row => !row || !valid(row))) return null
    return rows
  }

  function valid(row) {
    const date = Date.parse(row.date)
    const time = /^(?:[01]\d|2[0-3]):[0-5]\d$/
    return Number.isFinite(date) && new Date(date).toISOString().slice(0,10) === row.date &&
      time.test(row.startTime) && (!row.endTime || (time.test(row.endTime) && row.endTime > row.startTime))
  }

  function fromHtml(html) {
    const scripted = extractScriptExamRows(html)
    if (scripted?.length) return scripted
    if (!html.includes('<')) return scripted
    const page = new DOMParser().parseFromString(html, 'text/html')
    const table = page.querySelector('#exams')
    const rows = []
    for (const row of (table || page).querySelectorAll('tbody tr')) {
      const time = row.querySelector('.time')
      const span = parseExamTimeSpan(time?.textContent || row.textContent)
      if (!span) {
        if (time || (table && row.querySelectorAll('td').length > 1)) return null
        continue
      }
      const cell = row.querySelector('td:nth-child(2)')
      const type = cell?.querySelector('.tag-span, .tag, .badge, .label')?.textContent?.trim() || ''
      const name = cell?.querySelector('span:not(.tag-span,.tag,.badge,.label)')?.textContent?.trim() ||
        cell?.textContent?.replace(type, '').trim()
      if (!name || !valid(span)) return null
      const parts = time?.parentElement?.querySelectorAll('div:not(.time) span') ?? []
      const locations = parts.length ? parts : row.querySelectorAll('td:first-child span')
      const location = Array.from(locations, part => part.textContent?.trim() ?? '')
        .filter(part => part && !parseExamTimeSpan(part) && !part.includes('座位')).join(' ')
      const seat = row.querySelector('.seat, [class*="seat"]')?.textContent?.replace(/^座位[号]?[：:\s]*/, '').trim() ||
        row.textContent?.match(/座位[号]?[：:\s]*([A-Za-z0-9-]{1,12})/)?.[1]
      rows.push({ name, ...span, location, ...(seat ? {seat} : {}),
        type })
    }
    if (rows.length) return rows
    if (scripted || /暂无考试|没有考试安排|无考试安排/.test(page.body?.textContent || '')) return []
    return null
  }

  function fromPortrait(data, depth = 0) {
    if (!data || typeof data !== 'object' || depth > 6 || data.success === false) return null
    if (Array.isArray(data) && data.length) {
      const rows = normalizeRows(data)
      if (rows) return rows
    }
    for (const child of Object.values(data)) {
      const rows = fromPortrait(child, depth + 1)
      if (rows?.length) return rows
    }
    return null
  }

  const id = encodeURIComponent(student)
  const base = '/student/for-std/'
  let empty = false
  for (const path of ['exam-arrange/info/' + id, 'exam-arrange', 'student-portrait/getExamInfos?studentAssoc=' + id]) {
    try {
      const json = path.startsWith('student-portrait/')
      const data = await request(base + path, json)
      const rows = json ? fromPortrait(data) : fromHtml(data)
      if (rows?.length) return rows
      // Unrelated empty lists, login pages and malformed rows must not clear the cache.
      if (rows || (json && Array.isArray(data) && !data.length)) empty = true
    } catch (error) {
      if (error?.accountLocked || error?.message === 'JWXT requires sign-in') throw error
    }
  }
  return empty ? [] : null
}
