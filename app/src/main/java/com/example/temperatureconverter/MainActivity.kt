package com.example.temperatureconverter

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.core.view.isVisible
import com.example.temperatureconverter.databinding.ActivityMainBinding
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

class MainActivity : Activity() {
    private var _binding: ActivityMainBinding? = null
    private val binding get() = _binding ?: error("ViewBinding не создан")
    private var submitted = false
    private var currentRecord: SavedConversion? = null

    private data class SavedConversion(val value: Double, val from: String, val to: String, val result: Double)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState == null) {
            val prefs = getSharedPreferences(SettingsActivity.PREFERENCES, MODE_PRIVATE)
            binding.fromGroup.check(intArrayOf(R.id.fromC, R.id.fromF, R.id.fromK)[prefs.getInt(SettingsActivity.FROM, 0).coerceIn(0, 2)])
            binding.toGroup.check(intArrayOf(R.id.toC, R.id.toF, R.id.toK)[prefs.getInt(SettingsActivity.TO, 1).coerceIn(0, 2)])
        }
        binding.btnHistory.setOnClickListener { startActivity(Intent(this, HistoryActivity::class.java)) }
        binding.btnSettings.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        binding.btnSave.setOnClickListener {
            val record = currentRecord ?: return@setOnClickListener
            val saved = try {
                HistoryDb(this).use { it.add(record.value, record.from, record.to, record.result) } > 0
            } catch (_: android.database.sqlite.SQLiteException) {
                false
            }
            Toast.makeText(this, if (saved) R.string.saved_conversion else R.string.save_failed, Toast.LENGTH_SHORT).show()
            if (saved) {
                currentRecord = null
                binding.btnSave.isEnabled = false
            }
        }
        binding.inputValue.doAfterTextChanged { clearResult() }
        binding.fromGroup.setOnCheckedChangeListener { _, _ -> clearResult() }
        binding.toGroup.setOnCheckedChangeListener { _, _ -> clearResult() }
        binding.btnConvert.setOnClickListener {
            if (showConversion()) {
                getSystemService(InputMethodManager::class.java)
                    ?.hideSoftInputFromWindow(binding.inputValue.windowToken, 0)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("fromId", binding.fromGroup.checkedRadioButtonId)
        outState.putInt("toId", binding.toGroup.checkedRadioButtonId)
        outState.putBoolean("submitted", submitted)
        outState.putBoolean("saved", binding.resultBox.isVisible && currentRecord == null)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        binding.fromGroup.check(savedInstanceState.getInt("fromId", R.id.fromC))
        binding.toGroup.check(savedInstanceState.getInt("toId", R.id.toF))
        if (savedInstanceState.getBoolean("submitted")) {
            showConversion()
            if (savedInstanceState.getBoolean("saved")) {
                currentRecord = null
                binding.btnSave.isEnabled = false
            }
        }
    }

    private fun showConversion(): Boolean = with(binding) {
        submitted = true
        val from = when (fromGroup.checkedRadioButtonId) {
            R.id.fromF -> UnitOfTemperature.FAHRENHEIT
            R.id.fromK -> UnitOfTemperature.KELVIN
            else -> UnitOfTemperature.CELSIUS
        }
        val to = when (toGroup.checkedRadioButtonId) {
            R.id.toF -> UnitOfTemperature.FAHRENHEIT
            R.id.toK -> UnitOfTemperature.KELVIN
            else -> UnitOfTemperature.CELSIUS
        }
        val raw = inputValue.text.toString()
        when (val result = convertTemperature(raw, from, to)) {
            ConversionResult.InvalidNumber -> showError(R.string.invalid_number)
            ConversionResult.BelowAbsoluteZero -> showError(R.string.below_absolute_zero)
            is ConversionResult.Success -> {
                val fromUnit = unitLabel(from)
                val toUnit = unitLabel(to)
                currentRecord = SavedConversion(raw.trim().replace('−', '-').replace(',', '.').toDouble(),
                    fromUnit, toUnit, result.value)
                btnSave.isVisible = true
                btnSave.isEnabled = true
                val format = DecimalFormat("0.##", DecimalFormatSymbols(Locale.forLanguageTag("ru-RU")))
                inputValue.error = null
                resultText.text = getString(R.string.result_format, format.format(result.value), toUnit)
                resultBox.isVisible = true
                when {
                    result.value < 0 -> showColors(R.color.cold_page, R.drawable.panel_cold, R.drawable.ic_cold)
                    result.value > 0 -> showColors(R.color.warm_page, R.drawable.panel_warm, R.drawable.ic_warm)
                    else -> showNeutral()
                }
                return@with true
            }
        }
        false
    }

    private fun unitLabel(unit: UnitOfTemperature) = getString(when (unit) {
        UnitOfTemperature.CELSIUS -> R.string.celsius
        UnitOfTemperature.FAHRENHEIT -> R.string.fahrenheit
        UnitOfTemperature.KELVIN -> R.string.kelvin
    })

    private fun clearResult() = with(binding) {
        submitted = false
        inputValue.error = null
        resultBox.isVisible = false
        btnSave.isVisible = false
        currentRecord = null
        showNeutral()
    }

    private fun showError(message: Int) = with(binding) {
        inputValue.error = getString(message)
        resultBox.isVisible = false
        btnSave.isVisible = false
        currentRecord = null
        showNeutral()
    }

    private fun showNeutral() = showColors(R.color.page, R.drawable.panel_neutral, R.drawable.ic_thermometer)

    private fun showColors(color: Int, background: Int, icon: Int) = with(binding) {
        val screenColor = ContextCompat.getColor(this@MainActivity, color)
        root.setBackgroundColor(screenColor)
        window.statusBarColor = screenColor
        resultBox.setBackgroundResource(background)
        resultIcon.setImageResource(icon)
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
