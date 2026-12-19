package mn.anomos.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class BlockedActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val until = getSharedPreferences("block", Context.MODE_PRIVATE).getLong("until", 0L)
        val mins = maxOf(1L, (until - System.currentTimeMillis() + 59_999L) / 60_000L)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            setPadding(64, 64, 64, 64)
        }
        root.addView(TextView(this).apply {
            text = "Хориглол идэвхтэй"; setTextColor(Color.WHITE); textSize = 28f; gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "Шийтгэл дуустал $mins минут үлдсэн."; setTextColor(Color.LTGRAY); textSize = 16f
            gravity = Gravity.CENTER; setPadding(0, 24, 0, 48)
        })
        root.addView(Button(this).apply {
            text = "Anomos руу буцах"
            setOnClickListener {
                startActivity(Intent(this@BlockedActivity, MainActivity::class.java))
                finish()
            }
        })
        setContentView(root)
    }
}
