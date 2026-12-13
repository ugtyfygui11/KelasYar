package com.kelasyar.app

import android.app.TimePickerDialog
import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import java.util.Calendar
import java.util.Locale

class EditActivity : AppCompatActivity() {
    private var item: ClassItem? = null
    private var start = ""
    private var end = ""
    private val chips = LinkedHashMap<Int, Chip>()
    private val leads = listOf(0, 2, 5, 10)

    private lateinit var btnStart: MaterialButton
    private lateinit var btnEnd: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit)

        val id = intent.getStringExtra("id")
        item = Store.classes(this).firstOrNull { it.id == id }
        findViewById<TextView>(R.id.tvFormTitle).setText(if (item == null) R.string.new_class else R.string.edit_class)

        val group = findViewById<ChipGroup>(R.id.chipDays)
        val persian = Locale.getDefault().language == "fa"
        val order = if (persian)
            listOf(Calendar.SATURDAY, Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)
        else
            listOf(Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY)
        for (d in order) {
            val chip = Chip(this).apply {
                text = getString(when (d) {
                    Calendar.SATURDAY -> R.string.day_sat
                    Calendar.SUNDAY -> R.string.day_sun
                    Calendar.MONDAY -> R.string.day_mon
                    Calendar.TUESDAY -> R.string.day_tue
                    Calendar.WEDNESDAY -> R.string.day_wed
                    Calendar.THURSDAY -> R.string.day_thu
                    else -> R.string.day_fri
                })
                isCheckable = true
                isCheckedIconVisible = true
            }
            chips[d] = chip
            group.addView(chip)
        }

        val sp = findViewById<Spinner>(R.id.spLead)
        sp.adapter = ArrayAdapter.createFromResource(this, R.array.lead_options, android.R.layout.simple_spinner_item)
            .also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

        btnStart = findViewById(R.id.btnStart)
        btnEnd = findViewById(R.id.btnEnd)
        val edName = findViewById<TextInputEditText>(R.id.edName)
        val edUrl = findViewById<TextInputEditText>(R.id.edUrl)
        val edNid = findViewById<TextInputEditText>(R.id.edNid)
        val cbAll = findViewById<CheckBox>(R.id.cbAll)
        val swRetry = findViewById<MaterialSwitch>(R.id.swRetry)
        val edIdSel = findViewById<TextInputEditText>(R.id.edIdSel)
        val edBtnSel = findViewById<TextInputEditText>(R.id.edBtnSel)

        val shared = Store.sharedNid(this)
        val cur = item
        if (cur != null) {
            edName.setText(cur.name)
            edUrl.setText(cur.url)
            chips.forEach { (d, c) -> c.isChecked = cur.days.contains(d) }
            start = cur.start
            end = cur.end
            sp.setSelection(leads.indexOf(cur.lead).coerceAtLeast(0))
            val nid = Store.nid(this, cur.id)
            edNid.setText(nid)
            cbAll.isChecked = shared.isNotEmpty() && nid == shared
            swRetry.isChecked = cur.retry
            edIdSel.setText(cur.idSel)
            edBtnSel.setText(cur.btnSel)
            if (cur.idSel.isNotEmpty() || cur.btnSel.isNotEmpty()) findViewById<View>(R.id.advanced).visibility = View.VISIBLE
        } else {
            // new classes start with the shared national ID
            edNid.setText(shared)
            cbAll.isChecked = shared.isNotEmpty()
        }
        refreshTimes()

        btnStart.setOnClickListener { pickTime(start, false) }
        btnEnd.setOnClickListener { pickTime(end, true) }
        findViewById<View>(R.id.tvAdvanced).setOnClickListener {
            val a = findViewById<View>(R.id.advanced)
            a.visibility = if (a.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        findViewById<View>(R.id.btnCancel).setOnClickListener { finish() }
        findViewById<View>(R.id.btnSave).setOnClickListener {
            save(edName.text.toString().trim(), edUrl.text.toString().trim(), edNid.text.toString().trim(),
                cbAll.isChecked, swRetry.isChecked, sp.selectedItemPosition,
                edIdSel.text.toString().trim(), edBtnSel.text.toString().trim())
        }
    }

    private fun refreshTimes() {
        btnStart.text = if (start.isEmpty()) getString(R.string.f_not_set) else start
        btnEnd.text = if (end.isEmpty()) getString(R.string.f_not_set) else end
    }

    private fun pickTime(current: String, isEnd: Boolean) {
        val now = Calendar.getInstance()
        val (h, m) = if (current.isEmpty()) Pair(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)) else Times.parse(current)
        val dlg = TimePickerDialog(this, { _, hh, mm ->
            val v = String.format(Locale.US, "%02d:%02d", hh, mm)
            if (isEnd) end = v else start = v
            refreshTimes()
        }, h, m, true)
        if (isEnd) {
            dlg.setButton(DialogInterface.BUTTON_NEUTRAL, getString(R.string.clear)) { _, _ ->
                end = ""
                refreshTimes()
            }
        }
        dlg.show()
    }

    private fun toast(r: Int) = Toast.makeText(this, r, Toast.LENGTH_SHORT).show()

    private fun save(name: String, rawUrl: String, nid: String, all: Boolean, retry: Boolean,
                     leadIdx: Int, idSel: String, btnSel: String) {
        var url = rawUrl
        if (name.isEmpty()) return toast(R.string.e_name)
        if (url.isEmpty()) return toast(R.string.e_url)
        if (!url.matches(Regex("^https?://.*", RegexOption.IGNORE_CASE))) url = "https://$url"
        val days = chips.filter { it.value.isChecked }.keys.toList()
        if (days.isEmpty()) return toast(R.string.e_days)
        if (start.isEmpty()) return toast(R.string.e_start)
        if (nid.isNotEmpty() && !nid.matches(Regex("^\\d{10}$"))) return toast(R.string.e_nid)

        val list = Store.classes(this)
        val id = item?.id ?: ("c" + java.lang.Long.toString(System.currentTimeMillis(), 36))
        val updated = ClassItem(id, name, url, days, start, end, leads[leadIdx.coerceIn(0, leads.size - 1)], retry, idSel, btnSel)
        val idx = list.indexOfFirst { it.id == id }
        if (idx >= 0) list[idx] = updated else list.add(updated)
        Store.save(this, list)
        Store.setNid(this, id, nid)

        if (all && nid.isNotEmpty()) {
            list.forEach { Store.setNid(this, it.id, nid) }
            Store.setSharedNid(this, nid)
        } else if (!all && Store.sharedNid(this).isNotEmpty()) {
            Store.setSharedNid(this, "")
        }
        Scheduler.scheduleAll(this)
        finish()
    }
}
