# o motor nativo chama estas classes pelo nome
-keep class com.swordfish.libretrodroid.** { *; }
# .7z: partes opcionais que o app não usa
-dontwarn org.apache.commons.compress.**
-dontwarn org.objectweb.asm.**
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.dec.**
-dontwarn java.lang.reflect.**
