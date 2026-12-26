# Room entities
-keep class com.vm.dialer.data.db.** { *; }
-keepclassmembers class com.vm.dialer.core.model.** { *; }

# Keep Telecom service
-keep class com.vm.dialer.telecom.VmInCallService { *; }
-keep class com.vm.dialer.telecom.CallActionReceiver { *; }
-keep class com.vm.dialer.telecom.MissedCallReceiver { *; }
