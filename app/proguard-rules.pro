# Keep the Compose 1.8 fallback consistent in all optimized code paths.
# https://developer.android.com/reference/kotlin/androidx/compose/ui/ComposeUiFlags
-assumevalues class androidx.compose.ui.ComposeUiFlags {
    public static boolean isRectTrackingEnabled return false;
}
