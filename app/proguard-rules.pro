# Keep PDFBox-Android classes and resources
-keep class com.tom_roush.** { *; }
-dontwarn com.tom_roush.**

# Keep ML Kit
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn org.bouncycastle.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**

# Keep BouncyCastle used by PDFBox encryption
-keep class org.bouncycastle.** { *; }

# Keep app data models
-keep class com.hetkalariya.service.data.** { *; }
