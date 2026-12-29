# Compose / AndroidX / mochi-compose consumer rules are bundled automatically.
# Keep Android components, portal WebView clients, crypto/session helpers, and JS bridges.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep public class cn.nwpu.campus.*Activity
-keep public class cn.nwpu.campus.*Receiver
-keep public class cn.nwpu.campus.*Service
-keep public class cn.nwpu.campus.*WidgetProvider
-keep class cn.nwpu.campus.MainActivity$* { *; }
-keep class cn.nwpu.campus.NetworkFeeActivity$* { *; }
-keep class cn.nwpu.campus.AxxtSession** { *; }
-keep class cn.nwpu.campus.UnifiedAuthTracker { *; }
-keep class cn.nwpu.campus.AuthenticationPolicy { *; }
-keep class cn.nwpu.campus.PortalSessionPolicy { *; }
-keep class cn.nwpu.campus.PortalApiParsers { *; }
-keep class cn.nwpu.campus.BusApiParsers { *; }
-keep class cn.nwpu.campus.ExamStorage { *; }
-keep class cn.nwpu.campus.ScheduleModels$Exam { *; }
-keep class cn.nwpu.campus.NetworkFeeSync** { *; }
-keep class cn.nwpu.campus.NetworkFeeSession { *; }
-keep class cn.nwpu.campus.CampusSnapshot { *; }
-dontwarn org.json.**
