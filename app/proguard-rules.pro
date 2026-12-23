# ML Kit creates its component registrars by reflection; R8 must keep their constructors or
# translation never initializes ("Could not instantiate ...Registrar").
-keep class com.google.mlkit.**Registrar { <init>(); }
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
