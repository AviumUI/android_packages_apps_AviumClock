# Keep entry-point Activities, Services, and BroadcastReceivers
-keep class org.avium.clock.ClockActivity { *; }
-keep class org.avium.clock.AlarmAlertActivity { *; }
-keep class org.avium.clock.system.AlarmRingingService { *; }
-keep class org.avium.clock.system.ClockReceiver { *; }
-keep class org.avium.clock.system.ClockActionReceiver { *; }
-keep class org.avium.clock.ui.ClockViewModel { *; }

# Keep Kotlin coroutines ServiceLoader & Compose runtime classes used reflectively
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keep class * implements kotlinx.coroutines.internal.MainDispatcherFactory { *; }
-keep class kotlinx.coroutines.android.AndroidDispatcherFactory { *; }
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keep class * implements kotlinx.coroutines.CoroutineExceptionHandler { *; }

# Keep ViewModel constructors instantiated reflectively by ViewModelProvider
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>();
}
