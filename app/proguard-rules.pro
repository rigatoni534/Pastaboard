# ML Kit creates its component registrars by reflection; R8 must keep their constructors or
# translation never initializes ("Could not instantiate ...Registrar").
-keep class com.google.mlkit.**Registrar { <init>(); }
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }

# Pastaboard modules are loaded at runtime and link against these by name, so R8 must keep them
# whole: the module API, and the Kotlin runtime modules compile against.
-keep class com.rigatoni534.pastaboard.module.api.** { *; }
-keep class kotlin.** { *; }

# Room and androidx.startup build these by reflection when the process starts (WorkManager's
# database, startup initializers). v31 crashed on launch because R8 removed WorkDatabase_Impl's
# constructor, so keep them explicitly.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * implements androidx.startup.Initializer { <init>(); }
