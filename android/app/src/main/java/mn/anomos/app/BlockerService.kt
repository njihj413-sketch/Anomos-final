package mn.anomos.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

/** Хориглолт идэвхтэй үед сонгосон апп нээгдэх бүрд нүүр хуудас руу буцаана. */
class BlockerService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        val prefs = getSharedPreferences("block", Context.MODE_PRIVATE)
        val until = prefs.getLong("until", 0L)
        if (System.currentTimeMillis() >= until) return
        val blocked = prefs.getStringSet("pkgs", emptySet()) ?: emptySet()
        if (pkg !in blocked) return

        performGlobalAction(GLOBAL_ACTION_HOME)
        Toast.makeText(this, "Anomos: хориглол идэвхтэй", Toast.LENGTH_SHORT).show()
        try {
            startActivity(
                Intent(this, BlockedActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        } catch (_: Exception) {
            // Зарим төхөөрөмж дээр дэвсгэрээс нээлт хязгаарлагдсан байж болно. Нүүр хуудас руу буцаах ажиллана.
        }
    }

    override fun onInterrupt() {}
}
