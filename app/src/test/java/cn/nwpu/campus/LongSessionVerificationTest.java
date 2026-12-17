package cn.nwpu.campus;

import static cn.nwpu.campus.LongSessionVerification.Outcome.*;
import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Test;

public class LongSessionVerificationTest {
    private static JSONObject reply() throws Exception {
        return new JSONObject().put("code", 0).put("message", JSONObject.NULL)
                .put("data", new JSONObject().put("result", "ok"));
    }

    private static JSONObject status(Object status) throws Exception {
        JSONObject reply = reply();
        reply.getJSONObject("data").put("status", status);
        return reply;
    }

    @Test public void missingOrMalformedChallengeNeverSkipsVerification() throws Exception {
        assertNull(LongSessionVerification.required(null));
        assertNull(LongSessionVerification.required(new JSONObject().put("need", "unknown")));
        assertNull(LongSessionVerification.required(new JSONObject().put("need", JSONObject.NULL)));
        assertEquals(Boolean.TRUE, LongSessionVerification.required(new JSONObject().put("need", true)));
        assertEquals(Boolean.FALSE, LongSessionVerification.required(new JSONObject().put("need", false)));
        assertEquals("", LongSessionVerification.field(new JSONObject().put("state", JSONObject.NULL), "state"));
        assertEquals("", LongSessionVerification.field(new JSONObject().put("gid", new JSONObject()), "gid"));
    }

    @Test public void onlyConfirmedDeliveryOpensSmsPrompt() throws Exception {
        assertTrue(LongSessionVerification.sent(reply()));
        assertTrue(LongSessionVerification.sent(status(1)));
        assertFalse(LongSessionVerification.sent(null));
        assertFalse(LongSessionVerification.sent(new JSONObject().put("code", 0)));
        assertFalse(LongSessionVerification.sent(reply().put("code", 400)));
        assertFalse(LongSessionVerification.sent(reply().put("success", false)));
        assertFalse(LongSessionVerification.sent(status(9)));
        JSONObject failure = reply();
        failure.getJSONObject("data").put("result", "fail");
        assertFalse(LongSessionVerification.sent(failure));
    }

    @Test public void successfulRequestAloneDoesNotValidateCode() throws Exception {
        assertEquals(FAILED, LongSessionVerification.outcome(reply()));
        assertEquals(FAILED, LongSessionVerification.outcome(null));
        for (Object status : new Object[]{0, 1, 4, "unknown", JSONObject.NULL}) {
            assertEquals(FAILED, LongSessionVerification.outcome(status(status)));
        }
        assertEquals(FAILED, LongSessionVerification.outcome(status(2).put("code", 500)));
        assertEquals(FAILED, LongSessionVerification.outcome(status(2).put("success", false)));
        assertEquals(FAILED, LongSessionVerification.outcome(status(2).put("data", JSONObject.NULL)));
        JSONObject refused = status(2);
        refused.getJSONObject("data").put("result", "fail");
        assertEquals(FAILED, LongSessionVerification.outcome(refused));
    }

    @Test public void failedCodeCanOnlyBeRetriedByUserOnLiveChallenge() throws Exception {
        assertEquals(WRONG_CODE, LongSessionVerification.outcome(status(3)));
        assertEquals(EXPIRED, LongSessionVerification.outcome(status(9)));
        assertEquals(FAILED, LongSessionVerification.outcome(status(3).put("code", 429)));
        assertEquals(FAILED, LongSessionVerification.outcome(status(3).put("message", "操作频繁")));
        assertEquals(FAILED, LongSessionVerification.outcome(status(3).put("message", "已锁定")));
        assertEquals(VERIFIED, LongSessionVerification.outcome(status(2)));
        assertEquals(VERIFIED, LongSessionVerification.outcome(status("2")));
    }

    @Test public void failedOrCancelledChallengeDoesNotRestartLogin() throws Exception {
        AxxtSession.LoginResult result = AxxtSession.finishPasswordLogin("", "", null, "");
        assertFalse(result.success());
        assertFalse(result.needsMfa());
        assertFalse(result.error.isEmpty());
    }

    @Test public void rawErrorsAndPhoneNumbersAreNotDisplayed() throws Exception {
        assertEquals("手机尾号 9876", LongSessionVerification.phoneHint("000****9876"));
        assertEquals("手机尾号 9876", LongSessionVerification.phoneHint("00000009876"));
        assertEquals("", LongSessionVerification.phoneHint("untrusted server text 9876"));
        assertEquals("", LongSessionVerification.phoneHint(null));
        assertEquals("操作频繁，请稍后再试", LongSessionVerification.error(reply().put("code", 429), "失败"));
        assertEquals("失败", LongSessionVerification.error(reply().put("message", "private text"), "失败"));
        assertEquals("验证已失效，请重新开始", LongSessionVerification.error(status(9), "失败"));
        assertEquals("失败", LongSessionVerification.error(null, "失败"));
        assertEquals("无法连接校方认证服务，请稍后重试", AxxtSession.loginError(new Exception("private text")));
        assertEquals("验证超时，请稍后重试", AxxtSession.loginError(new java.net.SocketTimeoutException("private text")));
    }
}
