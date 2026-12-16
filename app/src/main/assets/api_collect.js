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
    const controller = typeof AbortController === "function" ? new AbortController() : null;
    const timer = controller ? setTimeout(() => controller.abort(), FETCH_TIMEOUT_MS) : null;
    try {
      const request = Object.assign({}, options || {}, {
        credentials: "include",
        cache: "no-store",
        signal: controller ? controller.signal : undefined
      });
      const target = new URL(url, location.href);
      if (SHARED_TOKEN && /(?:^|\.)nwpu\.edu\.cn$/i.test(target.hostname)) {
        request.headers = Object.assign({}, request.headers || {}, {
          "x-cas-token": SHARED_TOKEN
        });
      }
      return await fetch(target.href, request);
    } finally {
      if (timer) clearTimeout(timer);
    }
  };

  const fetchText = async (url) => {
    const response = await fetchResponse(url);
    const content = await response.text();
    if (isLockText(content)) throw accountLockedError();
    if (!response.ok) throw new Error("HTTP " + response.status + " " + url);
    return content;
  };

  const fetchJson = async (url) => {
    const response = await fetchResponse(url, {
      headers: { Accept: "application/json" }
    });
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
        ? { student: { name: table.name } } : null;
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
    return {
      phase: "grade_api_raw",
      gradeResponses,
      studentProfile: studentProfile || studentInfo,
      studentId,
      gpaResponse,
      rankResponse,
      complete: failedSemesters === 0,
      failedSemesterCount: failedSemesters
    };
  };

  const collectSchedule = async () => {
    const pageHtml = await fetchText("/student/for-std/course-table");
    const studentId = extractStudentId(pageHtml) || await waitForScheduleStudentId() ||
      studentIdOf(await fetchStudentInfo());
    if (!studentId) throw new Error("Student id unavailable");
    const choice = chooseInitialSemester(extractSemesters(pageHtml),
      localDateString(new Date()));
    const today = localDateString(new Date());
    const exams = fetchText("/student/for-std/exam-arrange/info/" + encodeURIComponent(studentId))
      .then(collectExamRows).catch(() => null);
    let index = choice.index;
    let semester;
    let printData;
    while (true) {
      semester = choice.sorted[index];
      const semesterId = encodeURIComponent(semester.id);
      [semester, printData] = await Promise.all([
        fetchJson("/student/ws/semester/get/" + semesterId).catch(() => semester),
        fetchTimetable(semester.id, studentId)
      ]);
      // 是否翻到下一学期以教务 endDate 为准（含考试周）；缺失时才按最后一
      // 项排课推算，避免考试周期间被误判为学期已结束。
      const effectiveEnd = dateValue(semester && semester.endDate)
        || lastActivityDate(semester, printData);
      if (!effectiveEnd || today <= effectiveEnd || index >= choice.sorted.length - 1) break;
      index++;
    }
    // 考试安排与课表同源，搭车一次读取；失败只影响考试数据，不影响课表更新。
    // 数据来自考试信息页面（HTML 表格，与成绩/课表页面的采集方式一致），
    // URL 为 /student/for-std/exam-arrange/info/{studentId}。请求失败时保持
    // null，原生层据此保留旧数据；成功但无考试时为空数组。
    const examRows = await exams;
    return { phase: "schedule_api_raw", semester, printData, examRows, studentId };
  };

  // 解析考试信息页面 #exams 表格：每行的 .time 为 "yyyy-MM-dd HH:mm~HH:mm"，
  // 第一个 td 内其余 span 是校区/楼栋/教室，第二个 td 是课程名与考试类型标签，
  // 行 class finished/unfinished 标记是否已结束。座位号由页面脚本另行渲染，
  // 原始 HTML 中不可得，保持为空。
  const collectExamRows = (html) => {
    const doc = new DOMParser().parseFromString(String(html || ""), "text/html");
    const rows = [];
    doc.querySelectorAll("#exams tbody tr").forEach((tr) => {
      const timeEl = tr.querySelector(".time");
      if (!timeEl) return;
      const match = String(timeEl.textContent || "").trim()
        .match(/(\d{4}-\d{2}-\d{2})\s+(\d{1,2}:\d{2})\s*~\s*(\d{1,2}:\d{2})/);
      if (!match) return;
      let location = "";
      const firstCell = timeEl.parentElement;
      if (firstCell) {
        const parts = [];
        firstCell.querySelectorAll("div:not(.time) span").forEach((span) => {
          const text = String(span.textContent || "").trim();
          if (text) parts.push(text);
        });
        location = parts.join(" ");
      }
      let name = "";
      let type = "";
      const nameCell = tr.querySelector("td:nth-child(2)");
      if (nameCell) {
        name = String(nameCell.querySelector("span")
          && nameCell.querySelector("span").textContent || "").trim();
        type = String(nameCell.querySelector(".tag-span")
          && nameCell.querySelector(".tag-span").textContent || "").trim();
      }
      if (!name) return;
      rows.push({
        name,
        date: match[1],
        startTime: match[2],
        endTime: match[3],
        location,
        type,
        finished: tr.classList.contains("finished")
      });
    });
    return rows;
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
      return result("target_error", { target: mode, message: current.message || "接口读取失败" });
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

  const busIdentity = () => {
    let value = "";
    try {
      value = cleanBusIdentity(localStorage.getItem("NO"));
    } catch (ignored) {}
    if (!value) value = cleanBusIdentity(BUS_NO);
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
    let no = busIdentity();
    if (!no) throw new Error("校车身份参数缺失，请先成功更新课表后重试");

    // The bus site occasionally leaves an old NO in WebView localStorage after
    // an account switch. Verify it through the read-only home menu first; when
    // the server rejects it, retry once with the current portal account.
    let identityError = "";
    let iconResponse = null;
    try {
      iconResponse = await busPost("/api/GetIcon", { GH: no, no });
      const error = busFailed(iconResponse) ? busResponseError(iconResponse) : "";
      if (isUnknownBusUser(error)) identityError = error;
    } catch (error) {
      // GetIcon is only an identity probe. A WAF/network failure must not
      // invalidate otherwise successful appointment data.
      identityError = "";
    }
    if (identityError && isUnknownBusUser(identityError) &&
        String(BUS_NO || "").trim() && String(BUS_NO).trim() !== no) {
      no = String(BUS_NO).trim();
      try { localStorage.removeItem("NO"); } catch (ignored) {}
      try { localStorage.setItem("NO", no); } catch (ignored) {}
      identityError = "";
      try {
        iconResponse = await busPost("/api/GetIcon", { GH: no, no });
        const error = busFailed(iconResponse) ? busResponseError(iconResponse) : "";
        identityError = isUnknownBusUser(error) ? error : "";
      } catch (error) {
        identityError = "";
      }
    }
    const today = new Date();
    const tomorrow = new Date(today.getTime() + 24 * 3600 * 1000);

    // 我的预约：「待核验」是页面默认筛选，再补一次不带状态的查询，
    // 以免审核中的记录被过滤掉。两次结果按内容去重。
    const reservations = [];
    const seen = new Set();
    let reservationError = identityError;
    let reservationRequests = 0;
    for (const status of ["待核验", ""]) {
      let response;
      try {
        response = await busPost("/api/GetMyAppointment", { YYRGH: no, YYZT: status, no });
      } catch (error) {
        if (!reservationError) reservationError = String(error && error.message || error || "").trim();
        continue;
      }
      if (busFailed(response) || !response.data ||
          !Array.isArray(response.data.list)) {
        if (!reservationError) reservationError = busResponseError(response);
        continue;
      }
      reservationRequests += 1;
      const data = response && response.data;
      const list = data && Array.isArray(data.list) ? data.list : [];
      list.forEach((item) => {
        const key = JSON.stringify(item);
        if (seen.has(key)) return;
        seen.add(key);
        reservations.push(item);
      });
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
        isSuccess: reservationRequests === 2,
        data: { list: reservations },
        message: reservationError
      },
      tripGroups: groups,
      routesComplete,
      reservationsComplete: reservationRequests === 2,
      tripsComplete: routesComplete && tripResponses === tripRequests,
      reservationError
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
