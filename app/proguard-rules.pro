# Preserve Kotlin metadata and runtime annotations required by Moshi KotlinJsonAdapterFactory & reflection
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,Signature,InnerClasses,EnclosingMethod
-keep class kotlin.Metadata { *; }
-keep class kotlin.reflect.jvm.internal.** { *; }

# Moshi reflection DTOs & JsonClass models (Vault, Backup, Automation Recipes, Project Workspace)
-keep,allowobfuscation @interface com.squareup.moshi.JsonClass
-keepclassmembers @com.squareup.moshi.JsonClass class * {
    *;
}
-keepclassmembers class com.vidiohatak.security.VaultStoredMetadata { *; }
-keepclassmembers class com.vidiohatak.security.VaultEntryDto { *; }
-keepclassmembers class com.vidiohatak.backup.BackupPayload { *; }
-keepclassmembers class com.vidiohatak.backup.BackupSchedulerDto { *; }
-keepclassmembers class com.vidiohatak.backup.BackupLinkDto { *; }
-keepclassmembers class com.vidiohatak.backup.BackupProjectDto { *; }
-keepclassmembers class com.vidiohatak.backup.BackupCategoryDto { *; }
-keepclassmembers class com.vidiohatak.backup.BackupPlaylistDto { *; }
-keepclassmembers class com.vidiohatak.backup.BackupBookmarkDto { *; }
-keepclassmembers class com.vidiohatak.backup.BackupAutomationRuleDto { *; }
-keepclassmembers class com.vidiohatak.automation.RecipeStoreDto { *; }
-keepclassmembers class com.vidiohatak.automation.WorkflowRecipeDto { *; }
-keepclassmembers class com.vidiohatak.projects.ProjectWorkspaceIndexDto { *; }
-keepclassmembers class com.vidiohatak.projects.ProjectMetaDto { *; }
-keepclassmembers class com.vidiohatak.projects.ProjectVersionDto { *; }
-keepclassmembers class com.vidiohatak.projects.CollaborationCommentDto { *; }
-keepclassmembers class com.vidiohatak.projects.CollaborationSuggestionDto { *; }

# Keep Moshi Kotlin reflect adapter constructors
-keepclassmembers class com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory {
    public <init>();
}

# Keep all WorkManager workers invoked via reflection (including DownloadWorker & AutoCleanupWorker)
-keepclassmembers class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.vidiohatak.downloader.DownloadWorker
-keep class com.vidiohatak.automation.AutoCleanupWorker

# Suppress harmless optional platform warnings from OkHttp/Conscrypt/BouncyCastle
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Strip verbose/debug logging calls in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int i(...);
    public static int d(...);
}
-assumenosideeffects class com.vidiohatak.core.AppLogger {
    public void d(...);
    public void w(...);
}

