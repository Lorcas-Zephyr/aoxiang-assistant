package cn.nwpu.campus;

import org.json.JSONObject;

/** 校方《安全手机+验证码 验证》：请求成功和验证码通过是两个不同的状态。 */
final class LongSessionVerification {
    enum Outcome { VERIFIED, WRONG_CODE, EXPIRED, FAILED }

    private LongSessionVerification() {}

    static String field(JSONObject object, String key) {
        if (object == null) return "";
        Object raw = object.opt(key);
        if (!(raw instanceof String || raw instanceof Number || raw instanceof Boolean)) return "";
        String value = raw.toString().trim();
        return "null".equalsIgnoreCase(value) ? "" : value;
    }

    static Boolean required(JSONObject data) {
        String flag = field(data, "need");
        if ("true".equalsIgnoreCase(flag) || "1".equals(flag)) return true;
        if ("false".equalsIgnoreCase(flag) || "0".equals(flag)) return false;
        return null;
    }

    private static String message(JSONObject response) {
        return field(response, "message") + field(response, "msg") + field(response, "error");
    }

    // Never display the raw service response. It can include authentication details.
    static String error(JSONObject response, String fallback) {
        if (response == null) return fallback;
        JSONObject data = response.optJSONObject("data");
        String text = message(response) + message(data);
        if (text.contains("锁定") || text.contains("冻结")) return "账号已锁定，请稍后再试";
        if ("429".equals(field(response, "code")) || text.contains("频繁")
                || text.contains("上限") || text.contains("次数过多")) return "操作频繁，请稍后再试";
        if ("9".equals(field(data, "status")) || text.contains("过期") || text.contains("失效")) {
            return "验证已失效，请重新开始";
        }
        return fallback;
    }

    private static boolean failed(JSONObject object) {
        if (object == null) return true;
        String error = field(object, "error");
        return (object.has("success") && !object.optBoolean("success", false))
                || (!error.isEmpty() && !"false".equalsIgnoreCase(error) && !"0".equals(error));
    }

    // https://authx-docs.nwpu.edu.cn/authx/index.html#/guide/attest/guard/securephone
    private static boolean accepted(JSONObject response, JSONObject data) {
        return "0".equals(field(response, "code")) && "ok".equalsIgnoreCase(field(data, "result"))
                && !failed(response) && !failed(data) && error(response, "").isEmpty();
    }

    static boolean sent(JSONObject response) {
        JSONObject data = response == null ? null : response.optJSONObject("data");
        return accepted(response, data) && (!data.has("status") || "1".equals(field(data, "status")));
    }

    static Outcome outcome(JSONObject response) {
        JSONObject data = response == null ? null : response.optJSONObject("data");
        String status = field(data, "status");
        if ("9".equals(status)) return Outcome.EXPIRED;
        if (!accepted(response, data)) return Outcome.FAILED;
        if ("3".equals(status)) return Outcome.WRONG_CODE;
        if ("2".equals(status)) return Outcome.VERIFIED;
        return Outcome.FAILED;
    }

    static String phoneHint(String phone) {
        String value = phone == null ? "" : phone.trim();
        return value.matches("[+0-9* -]{3,}[0-9]{4}") ? "手机尾号 " + value.substring(value.length() - 4) : "";
    }
}
