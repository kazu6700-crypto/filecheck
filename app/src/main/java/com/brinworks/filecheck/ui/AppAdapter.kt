package com.brinworks.filecheck.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.brinworks.filecheck.R
import com.brinworks.filecheck.engine.AppFinding
import com.brinworks.filecheck.engine.formatDate

class AppAdapter(private val onClick: (AppFinding) -> Unit) :
    RecyclerView.Adapter<AppAdapter.VH>() {

    private var items: List<AppFinding> = emptyList()

    fun submit(list: List<AppFinding>) {
        items = list
        notifyDataSetChanged()
    }

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val dot: View = v.findViewById(R.id.dot)
        val tvTitle: TextView = v.findViewById(R.id.tvAppTitle)
        val tvMeta: TextView = v.findViewById(R.id.tvAppMeta)
        val tvEvidence: TextView = v.findViewById(R.id.tvAppEvidence)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        return VH(v)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val a = items[position]
        val ctx = holder.itemView.context
        holder.tvTitle.text = a.label
        val installed = if (a.firstInstallTime > 0) formatDate(a.firstInstallTime) else "알 수 없음"
        holder.tvMeta.text = "출처: ${a.installerLabel} · 최초 설치 ${installed} · ${a.packageName}"
        holder.tvEvidence.text = if (a.evidence.isEmpty()) {
            "확인된 근거 없음"
        } else {
            a.evidence.joinToString("\n") { "· ${it.text}" }
        }
        val colors = ThemeColorsProvider.of(ctx)
        val color = if (a.flagged) colors.caution else colors.dotIdle
        holder.dot.backgroundTintList = ColorStateList.valueOf(color)
        holder.itemView.setOnClickListener { onClick(a) }
    }
}
