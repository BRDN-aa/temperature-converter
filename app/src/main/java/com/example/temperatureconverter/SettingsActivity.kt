package com.example.temperatureconverter

import android.app.Activity
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView

class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val gutter = (20 * resources.displayMetrics.density).toInt()
            setPadding(gutter, gutter, gutter, gutter)
        }
        column.addView(TextView(this).apply {
            setText(R.string.settings)
            setTextAppearance(R.style.TitleText)
        })
        column.addView(TextView(this).apply { setText(R.string.default_units_help) })
        fun makeChoice(label: Int, key: String, default: Int): Spinner {
            val spinner = Spinner(this).apply {
                id = if (key == FROM) 100001 else 100002
                adapter = ArrayAdapter(this@SettingsActivity, android.R.layout.simple_spinner_dropdown_item,
                    listOf(getString(R.string.celsius), getString(R.string.fahrenheit), getString(R.string.kelvin)))
                setSelection(prefs.getInt(key, default))
            }
            column.addView(TextView(this).apply {
                setText(label)
                labelFor = spinner.id
            })
            column.addView(spinner)
            return spinner
        }
        val from = makeChoice(R.string.from_label, FROM, 0)
        val to = makeChoice(R.string.to_label, TO, 1)
        fun addButton(label: Int, action: () -> Unit) {
            column.addView(Button(this).apply {
                setText(label)
                isAllCaps = false
                setOnClickListener { action() }
            })
        }
        addButton(R.string.save_defaults) {
            prefs.edit().putInt(FROM, from.selectedItemPosition).putInt(TO, to.selectedItemPosition).apply()
            finish()
        }
        column.addView(TextView(this).apply {
            setText(R.string.about)
            setTextAppearance(R.style.LabelText)
        })
        column.addView(TextView(this).apply {
            setText(R.string.about_text)
        })
        addButton(R.string.back) { finish() }
        setContentView(ScrollView(this).apply { addView(column) })
    }

    companion object {
        const val PREFERENCES = "converter_defaults"
        const val FROM = "default_from"
        const val TO = "default_to"
    }
}
