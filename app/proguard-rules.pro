-keep class io.github.martinezanthony.qslider.** { *; }
-keepclassmembers class io.github.martinezanthony.qslider.** { *; }

-keep class * implements androidx.viewbinding.ViewBinding { *; }
-keepclassmembers class * implements androidx.viewbinding.ViewBinding {
    public static * inflate(android.view.LayoutInflater);
    public static * inflate(android.view.LayoutInflater, android.view.ViewGroup, boolean);
}

-dontwarn kotlin.**
-dontwarn kotlinx.**

-keepnames class * extends android.app.Activity
-keepnames class * extends android.app.Service
-keepnames class * extends android.content.BroadcastReceiver
-keepnames class * extends android.app.Fragment
-keepnames class * extends androidx.fragment.app.Fragment