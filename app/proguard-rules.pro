# Keep the modern LSPosed API entry class name referenced by META-INF/xposed/java_init.list.
-keep class com.mingyu0401.magicbox.lsp.MagicBoxModule { *; }
-keep class com.mingyu0401.magicbox.MagicBoxApplication { *; }
-keep class com.mingyu0401.magicbox.MainActivity { *; }

# libxposed service interfaces are bound through the framework.
-keep interface io.github.libxposed.service.** { *; }
-keep class io.github.libxposed.service.** { *; }

# Reflection-based calls on framework classes are string based; no keep needed for them.
-dontwarn java.lang.reflect.AnnotatedType
