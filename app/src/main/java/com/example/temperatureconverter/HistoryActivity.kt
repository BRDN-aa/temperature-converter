package com.example.temperatureconverter

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date

abstract class HistoryScreen : Activity() {
    protected fun number(value: Double): String = NumberFormat.getNumberInstance().apply {
        maximumFractionDigits = 4
        isGroupingUsed = false
    }.format(value)

    protected fun unit(value: String): String = when {
        "°C" in value || "цельс" in value.lowercase() || value == "CELSIUS" -> "°C"
        "°F" in value || "фарен" in value.lowercase() || value == "FAHRENHEIT" -> "°F"
        else -> "K"
    }

    protected fun summary(entry: HistoryEntry) =
        "${number(entry.input)} ${unit(entry.from)} → ${number(entry.result)} ${unit(entry.to)}"

    protected fun date(entry: HistoryEntry): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(entry.time))

    protected fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    protected fun label(text: String, size: Float = 16f) = TextView(this).apply {
        this.text = text
        textSize = size
        setPadding(0, dp(7), 0, dp(7))
    }

    protected fun dp(size: Int) = (resources.displayMetrics.density * size).toInt()

    protected fun action(text: String, click: () -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        setOnClickListener { click() }
    }

    protected fun page(title: String): LinearLayout {
        val base = column().apply { setPadding(dp(16), dp(12), dp(16), dp(20)) }
        base.addView(action("‹ Назад") { finish() })
        base.addView(label(title, 28f))
        setContentView(ScrollView(this).apply { addView(base); isFillViewport = true })
        return base
    }

    protected fun open(screen: Class<out Activity>, id: Long = -1L) {
        startActivity(Intent(this, screen).apply { if (id > 0) putExtra(HistoryEntry.ID, id) })
    }

    protected fun select(options: List<String>, onSelected: () -> Unit = {}): Spinner {
        val control = Spinner(this)
        val items = ArrayAdapter(this, android.R.layout.simple_spinner_item, options)
        items.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        control.adapter = items
        control.minimumHeight = dp(48)
        control.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) = onSelected()
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
        return control
    }
}

class HistoryActivity : HistoryScreen() {
    private var onlyFavorites = false
    private lateinit var query: EditText
    private lateinit var filter: Spinner
    private lateinit var sort: Spinner
    private lateinit var results: LinearLayout
    private var entries = emptyList<HistoryEntry>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val body = page("История")
        body.addView(action("Добавить") { open(EditEntryActivity::class.java) })
        body.addView(android.widget.CheckBox(this).apply {
            text = "Только избранные"
            isChecked = onlyFavorites
            setOnCheckedChangeListener { _, checked ->
                onlyFavorites = checked
                render()
            }
        })
        query = EditText(this).apply {
            hint = "Поиск по значениям или заметке"
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT
        }
        body.addView(query)
        body.addView(label("Исходная единица"))
        filter = select(listOf("Все единицы", "°C", "°F", "K")) { render() }
        body.addView(filter)
        body.addView(label("Порядок"))
        sort = select(listOf("Сначала новые", "Сначала старые", "По значению результата")) { render() }
        body.addView(sort)
        results = column()
        body.addView(results)
        query.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = render()
            override fun afterTextChanged(s: Editable?) = Unit
        })
    }

    override fun onResume() {
        super.onResume()
        entries = HistoryDb(this).use { it.all() }
        render()
    }

    private fun render() {
        if (!::results.isInitialized) return
        val term = query.text.toString().trim().lowercase()
        var visible = entries.filter {
            (!onlyFavorites || it.favorite) &&
                (filter.selectedItemPosition <= 0 || unit(it.from) == filter.selectedItem.toString()) &&
                "${summary(it)} ${it.note} ${it.input} ${it.result}".lowercase().contains(term)
        }
        visible = when (sort.selectedItemPosition) {
            1 -> visible.reversed()
            2 -> visible.sortedBy { it.result }
            else -> visible
        }
        results.removeAllViews()
        results.addView(label("Записей: ${visible.size}"))
        if (visible.isEmpty()) results.addView(label(if (entries.isEmpty()) "История пока пуста" else "Нет подходящих записей"))
        for (entry in visible) {
            val star = if (entry.favorite) "★ " else ""
            val note = if (entry.note.isBlank()) "" else "\n${entry.note.take(80)}"
            results.addView(action("$star${summary(entry)}\n${date(entry)}$note") {
                open(EntryDetailActivity::class.java, entry.id)
            }, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }
}

class EntryDetailActivity : HistoryScreen() {
    override fun onResume() {
        super.onResume()
        val id = intent.getLongExtra(HistoryEntry.ID, -1L)
        val entry = HistoryDb(this).use { it.find(id) }
        val body = page("Запись")
        if (entry == null) {
            body.addView(label("Запись не найдена"))
            return
        }
        body.addView(label(summary(entry), 23f))
        body.addView(label(date(entry)))
        body.addView(label(if (entry.note.isEmpty()) "Без заметки" else entry.note))
        body.addView(action(if (entry.favorite) "Убрать из избранного" else "Добавить в избранное") {
            HistoryDb(this).use { it.setFavorite(id, !entry.favorite) }
            recreate()
        })
        body.addView(action("Редактировать") { open(EditEntryActivity::class.java, id) })
        body.addView(action("Удалить") {
            AlertDialog.Builder(this).setTitle("Удалить запись?")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить") { _, _ ->
                    HistoryDb(this).use { it.delete(id) }
                    finish()
                }.show()
        })
    }
}

class EditEntryActivity : HistoryScreen() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getLongExtra(HistoryEntry.ID, -1L)
        val old = HistoryDb(this).use { it.find(id) }
        val body = page(if (id > 0) "Редактирование" else "Новая запись")
        if (id > 0 && old == null) {
            body.addView(label("Запись не найдена"))
            return
        }
        val units = listOf("°C", "°F", "K")
        val temperature = EditText(this).apply {
            hint = "Значение, например −10,5"
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
            if (old != null) setText(old.input.toString())
        }
        val from = select(units)
        val to = select(units)
        val note = EditText(this).apply {
            hint = "Заметка (необязательно)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setText(old?.note.orEmpty())
        }
        from.setSelection(if (old == null) 0 else units.indexOf(unit(old.from)))
        to.setSelection(if (old == null) 1 else units.indexOf(unit(old.to)))
        body.addView(label("Температура"))
        body.addView(temperature)
        body.addView(label("Из"))
        body.addView(from)
        body.addView(label("В"))
        body.addView(to)
        body.addView(note)
        body.addView(action("Сохранить") {
            val raw = temperature.text.toString().trim().replace('−', '-').replace(',', '.')
            val input = raw.toDoubleOrNull()
            val source = from.selectedItemPosition.coerceIn(0, 2)
            val target = to.selectedItemPosition.coerceIn(0, 2)
            when (val result = convertTemperature(raw, UnitOfTemperature.values()[source], UnitOfTemperature.values()[target])) {
                is ConversionResult.Success -> {
                    if (input != null) HistoryDb(this).use {
                        val memo = note.text.toString().trim()
                        if (old == null) it.add(input, units[source], units[target], result.value, memo)
                        else it.update(old.id, input, units[source], units[target], result.value, memo)
                    }
                    finish()
                }
                ConversionResult.BelowAbsoluteZero -> temperature.error = "Ниже абсолютного нуля"
                ConversionResult.InvalidNumber -> temperature.error = "Введите действительное число"
            }
        })
    }
}
