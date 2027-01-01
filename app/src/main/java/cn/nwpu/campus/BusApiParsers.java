package cn.nwpu.campus;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * hq-bus.nwpu.edu.cn H5 接口的纯解析层。
 *
 * 全部输入都是页面内 fetch 拿到的原始 JSON，不依赖 Android 类型，便于单元测试。
 * 接口细节见 docs/HQ_BUS_API.md。
 */
final class BusApiParsers {
    private BusApiParsers() {}

    /** 响应统一包装 {"isSuccess":bool,"data":...,"IsOpenDialog":bool}。 */
    static boolean isSuccess(JSONObject response) {
        return response != null && response.optBoolean("isSuccess", false);
    }

    /** /api/GetRouteByType 的 data 段；失败返回空列表。 */
    static List<BusModels.Route> routes(JSONObject response) {
        List<BusModels.Route> out = new ArrayList<>();
        JSONObject data = data(response);
        JSONArray items = data == null ? null : data.optJSONArray("filteredBusRoutes");
        if (items == null) return out;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            BusModels.Route route = new BusModels.Route();
            route.objId = text(item, "Objid", "objId", "ObjId");
            route.type = text(item, "Type", "type");
            route.name = text(item, "Name", "name");
            route.startStation = text(item, "StartStation", "startStation");
            route.endStation = text(item, "EndStation", "endStation");
            route.studentCharge = text(item, "StudentCharge", "studentCharge");
            route.staffCharge = text(item, "TeacherStaffCharge", "teacherStaffCharge");
            if (!route.objId.isEmpty() || !route.name.isEmpty()) out.add(route);
        }
        return out;
    }

    /** 通勤车可提前预约天数 (reservationDays.TQYYXZTS)。缺失时返回 0。 */
    static int reserveDays(JSONObject response) {
        JSONObject data = data(response);
        JSONObject days = data == null ? null : data.optJSONObject("reservationDays");
        if (days == null) return 0;
        return positiveInt(days.opt("TQYYXZTS"));
    }

    /**
     * /api/GetReserveInfoList 的 data 段：某日某线路的全部班次。
     *
     * 字段含义（已用两次采集交叉验证）：
     * yyrs=已预约人数，kyyrs=该班次总名额，余位 = kyyrs - yyrs；
     * sfkyy 是服务端给出的“现在能否预约”，优先于本地推算。
     */
    static List<BusModels.Trip> trips(JSONObject response, String isoDate, BusModels.Route route) {
        List<BusModels.Trip> out = new ArrayList<>();
        JSONArray items = array(response);
        if (items == null) return out;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            BusModels.Trip trip = new BusModels.Trip();
            trip.date = isoDate == null ? "" : isoDate;
            trip.routeId = route == null ? "" : route.objId;
            trip.routeName = route == null ? "" : route.name;
            trip.objId = text(item, "objId", "Objid");
            trip.departTime = text(item, "fcsj", "FCSJ");
            trip.booked = positiveInt(item.opt("yyrs"));
            trip.capacity = positiveInt(item.opt("kyyrs"));
            trip.remaining = trip.capacity > 0 ? Math.max(0, trip.capacity - trip.booked) : -1;
            trip.open = item.optBoolean("sfkyy", false);
            trip.deadline = text(item, "yyjzxx", "YYJZXX");
            trip.hint = text(item, "tsxx", "TSXX");
            trip.note = text(item, "bcms", "BCMS");
            if (!trip.objId.isEmpty() || !trip.departTime.isEmpty()) out.add(trip);
        }
        return out;
    }

    /** /api/GetMyAppointment 的 data.list（或直接数组）：我的预约。 */
    static List<BusModels.Reservation> reservations(JSONObject response) {
        List<BusModels.Reservation> out = new ArrayList<>();
        if (response == null) return out;
        JSONArray list = array(response);
        if (list == null) {
            JSONObject data = data(response);
            if (data == null) return out;
            for (String candidate : new String[]{"list", "List", "rows", "Rows", "data", "Data", "items", "Items"}) {
                list = data.optJSONArray(candidate);
                if (list != null) break;
            }
        }
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.optJSONObject(i);
            if (item == null) continue;
            BusModels.Reservation reservation = new BusModels.Reservation();
            reservation.orderNo = text(item, "yydh", "yybh", "orderNo", "orderId", "objId", "objid", "id", "djh", "bh", "code", "appointmentId");
            reservation.status = text(item, "yyzt", "status", "zt", "state", "hyzt", "shzt", "auditStatus", "verifyStatus");
            reservation.reviewer = text(item, "shr", "reviewer", "auditor", "shrxm");
            reservation.routeName = text(item, "xlmc", "routeName", "lineName", "bcmc", "xl", "name", "route", "clmc", "qzd");
            if (reservation.routeName.isEmpty()) {
                String startSt = text(item, "startStation", "qd", "scd", "qsd", "cfd", "sfz", "qsz");
                String endSt = text(item, "endStation", "zd", "xcd", "zdd", "mdd", "zdz");
                if (!startSt.isEmpty() && !endSt.isEmpty()) {
                    reservation.routeName = startSt + " → " + endSt;
                } else if (!startSt.isEmpty()) {
                    reservation.routeName = startSt;
                } else if (!endSt.isEmpty()) {
                    reservation.routeName = endSt;
                }
            }
            String rawDate = text(item, "ccrq", "yyrq", "fcrq", "rq", "date", "startDate", "ccsj", "departDate", "rideDate");
            String rawTime = text(item, "fcsj", "sjd", "ccsj", "time", "departTime", "startTime", "fcsjd", "yysjd");
            reservation.date = isoDate(rawDate);
            if (reservation.date.isEmpty() && !rawTime.isEmpty()) {
                java.time.LocalDate parsedFromTime = BusModels.parseDate(rawTime);
                if (parsedFromTime != null) reservation.date = parsedFromTime.toString();
            }
            reservation.departTime = isoTime(rawTime);
            if (reservation.departTime.isEmpty() && !rawDate.isEmpty()) {
                java.time.LocalTime parsedFromDate = BusModels.parseTime(rawDate);
                if (parsedFromDate != null) {
                    reservation.departTime = String.format(java.util.Locale.ROOT, "%02d:%02d",
                            parsedFromDate.getHour(), parsedFromDate.getMinute());
                }
            }
            // Note: yktyfddh is 一卡通预付订单号 (payment order ID), NOT a driver phone number.
            reservation.driverPhone = text(item, "sjdh", "driverPhone", "lxdh", "phone", "tel");
            reservation.fee = text(item, "fy", "je", "fee", "money", "charge", "jg", "amount");
            reservation.noticeUrl = text(item, "yyxz", "noticeUrl");
            reservation.summary = summarize(reservation);
            if (!reservation.key().trim().isEmpty()) out.add(reservation);
        }
        return out;
    }

    private static JSONObject data(JSONObject response) {
        return response == null ? null : response.optJSONObject("data");
    }

    /** data 有时是数组（班次列表），有时是对象，这里统一取数组。 */
    private static JSONArray array(JSONObject response) {
        if (response == null || response.isNull("data")) return null;
        Object raw = response.opt("data");
        if (raw instanceof JSONArray) return (JSONArray) raw;
        return null;
    }

    /**
     * 预约接口的日期/时刻格式未知，统一归一化：
     * 能解析的换成 yyyy-MM-dd / HH:mm，解析不了就原样保留。
     */
    private static String isoDate(String raw) {
        java.time.LocalDate date = BusModels.parseDate(raw);
        return date == null ? raw : date.toString();
    }

    private static String isoTime(String raw) {
        java.time.LocalTime time = BusModels.parseTime(raw);
        return time == null ? raw : String.format(java.util.Locale.ROOT, "%02d:%02d",
                time.getHour(), time.getMinute());
    }

    private static String text(JSONObject item, String... keys) {
        for (String key : keys) {
            if (!item.has(key) || item.isNull(key)) continue;
            Object raw = item.opt(key);
            if (raw == null) continue;
            String value = String.valueOf(raw).trim();
            if (!value.isEmpty() && !"null".equalsIgnoreCase(value) && !"undefined".equalsIgnoreCase(value)) {
                return value;
            }
        }
        java.util.Iterator<String> names = item.keys();
        while (names.hasNext()) {
            String actualKey = names.next();
            if (actualKey == null || item.isNull(actualKey)) continue;
            for (String key : keys) {
                if (!actualKey.equalsIgnoreCase(key)) continue;
                Object raw = item.opt(actualKey);
                if (raw == null) continue;
                String value = String.valueOf(raw).trim();
                if (!value.isEmpty() && !"null".equalsIgnoreCase(value) && !"undefined".equalsIgnoreCase(value)) {
                    return value;
                }
            }
        }
        return "";
    }

    private static int positiveInt(Object raw) {
        if (raw == null || raw == JSONObject.NULL) return 0;
        try {
            String value = String.valueOf(raw).replaceAll("[^0-9]", "");
            return value.isEmpty() ? 0 : Integer.parseInt(value);
        } catch (Exception ignored) {
            return 0;
        }
    }

    /** 只展示已经确认过含义的字段，避免把接口中的内部或敏感字段直接暴露到界面。 */
    private static String summarize(BusModels.Reservation reservation) {
        List<String> parts = new ArrayList<>();
        if (!reservation.fee.isEmpty()) parts.add("费用 " + reservation.fee + " 元");
        return String.join(" · ", parts);
    }
}
