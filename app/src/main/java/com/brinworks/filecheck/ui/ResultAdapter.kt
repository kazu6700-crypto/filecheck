package com.brinworks.filecheck.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.brinworks.filecheck.R
import com.brinworks.filecheck.engine.ExemptionKind
import com.brinworks.filecheck.engine.ResultCategory
import com.brinworks.filecheck.engine.ResultItem
import com.google.android.material.button.MaterialButton

/**
 * 결과 목록(가상화). 기본은 접힌 상태(제목 + 한 줄 판정)이고, 탭하면 근거 전문이 펼쳐진다.
 * V7.0: 주의 항목에는 「이 앱은 안전해요(다시 안 띄우기)」 / 「이 주소는 안전해요(다시 안 띄우기)」 버튼을
 * 붙인다(확인된 위협에는 붙지 않는다). 무시된 항목은 「무시 해제」 버튼을 보여 준다.
 */
class ResultAdapter : RecyclerView.Adapter<ResultAdapter.VH>() {

    private var items: List<ResultItem> = emptyList()
    private val expanded = HashSet<String>()
    private val animated = HashSet<String>()

    /** V7.0: 예외 버튼을 누르셨을 때(무시 → 추가, 무시 해제 → 삭제). */
    var onExemptToggle: ((ResultItem) -> Unit)? = null

    fun submit(list: List<ResultItem>) {
        items = list
        notifyDataSetChanged()
    }

    fun expandAll(expand: Boolean) {
        if (expand) {
            items.forEach { expanded.add(it.id) }
        } else {
            expanded.clear()
        }
        notifyDataSetChanged()
    }

    fun isExpanded(id: String): Boolean = expanded.contains(id)

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val row: View = v.findViewById(R.id.resultRow)
        val dot: View = v.findViewById(R.id.dot)
        val tvTitle: TextView = v.findViewById(R.id.tvResultTitle)
        val tvSubtitle: TextView = v.findViewById(R.id.tvResultSubtitle)
        val tvVerdict: TextView = v.findViewById(R.id.tvResultVerdict)
        val tvChevron: TextView = v.findViewById(R.id.tvChevron)
        val tvDetails: TextView = v.findViewById(R.id.tvResultDetails)
        val exemptBox: View = v.findViewById(R.id.exemptBox)
        val btnExempt: MaterialButton = v.findViewById(R.id.btnExempt)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_result, parent, false)
        return VH(v)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val ctx = holder.itemView.context
        holder.tvTitle.text = item.title
        holder.tvSubtitle.text = item.subtitle
        holder.tvSubtitle.visibility = if (item.subtitle.isBlank()) View.GONE else View.VISIBLE
        holder.tvVerdict.text = item.displayVerdict

        val colors = ThemeColorsProvider.of(ctx)
        val color = when (item.category) {
            ResultCategory.THREAT -> colors.navy
            ResultCategory.CAUTION -> colors.caution
            ResultCategory.INFO -> colors.accent
            ResultCategory.NORMAL -> colors.dotIdle
        }
        holder.dot.backgroundTintList = ColorStateList.valueOf(color)

        val isOpen = expanded.contains(item.id)
        holder.tvDetails.visibility = if (isOpen) View.VISIBLE else View.GONE
        holder.tvChevron.text = if (isOpen) "▾" else "▸"
        if (isOpen) {
            holder.tvDetails.text = Anim.detailsText(item)
        }

        holder.row.setOnClickListener {
            if (expanded.contains(item.id)) expanded.remove(item.id) else expanded.add(item.id)
            notifyItemChanged(holder.bindingAdapterPosition)
        }

        // V7.0: 예외('이 앱은 안전해요') 버튼 — 주의 항목과 무시된 항목에만 보입니다.
        val canExempt = item.exemptionKind != null && !item.exemptionKey.isNullOrEmpty() && (item.caution || item.exempted)
        holder.exemptBox.visibility = if (canExempt) View.VISIBLE else View.GONE
        if (canExempt) {
            holder.btnExempt.text = when {
                item.exempted -> ctx.getString(R.string.exemption_undo)
                item.exemptionKind == ExemptionKind.APP -> ctx.getString(R.string.exemption_action_app)
                else -> ctx.getString(R.string.exemption_action_link)
            }
            holder.btnExempt.setOnClickListener { onExemptToggle?.invoke(item) }
        } else {
            holder.btnExempt.setOnClickListener(null)
        }

        // 처음 나타날 때만 짧게 페이드(스크롤 재사용 때는 반복하지 않는다).
        if (animated.add(item.id)) {
            holder.itemView.alpha = 0f
            holder.itemView.animate().alpha(1f).setDuration(180).start()
        } else {
            holder.itemView.alpha = 1f
        }
    }
}
