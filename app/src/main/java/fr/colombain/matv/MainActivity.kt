package fr.colombain.matv

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

// Étape 0 : appli vide pour valider la chaîne GitHub → Downloader → Formuler
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val title = TextView(this).apply {
            text = "Ma TV"
            textSize = 48f
            setTextColor(Color.parseColor("#F2F4F8"))
            gravity = Gravity.CENTER
        }
        val version = TextView(this).apply {
            text = "Version ${packageManager.getPackageInfo(packageName, 0).versionName} — installation réussie"
            textSize = 20f
            setTextColor(Color.parseColor("#8A93A3"))
            gravity = Gravity.CENTER
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0E1116"))
            addView(title)
            addView(version)
        })
    }
}
